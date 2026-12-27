package ru.macstudio.colorpicker.app;

import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

import ru.macstudio.colorpicker.data.asset.StandGeometryBinarySource;
import ru.macstudio.colorpicker.data.json.JsonColorStateRepository;
import ru.macstudio.colorpicker.data.storage.OutputPathResolver;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;
import ru.macstudio.colorpicker.domain.service.AssignmentService;
import ru.macstudio.colorpicker.domain.service.ColorSelectionService;
import ru.macstudio.colorpicker.domain.service.PaletteService;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.StandCommand;
import ru.macstudio.colorpicker.presentation.controller.StandOrbitPose;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StandRotationState;
import ru.macstudio.colorpicker.presentation.render.StandEngineListener;
import ru.macstudio.colorpicker.presentation.render.StandRenderEngine;

/** CLI-режим --stand-poster: кадры рендера в PNG и отчёт о цвете вырезов, без окна. */
public final class StandPosterRunner {
    private final PaletteService paletteService;

    public StandPosterRunner(PaletteService paletteService) {
        this.paletteService = paletteService;
    }

    public int run(CliOptions options, PrintStream out, PrintStream err) {
        PosterListener listener = new PosterListener();
        try {
            int[] size = parseSize(options.posterSize());
            int[] palette = loadPalette(options);
            StandGeometry geometry = loadGeometry(options);
            StandRenderEngine engine = new StandRenderEngine(geometry, listener);
            if (!GraphicsEnvironment.isHeadless()) {
                SwingUtilities.invokeAndWait(() -> Toolkit.getDefaultToolkit());
            }
            engine.start();
            engine.send(new StandCommand.Stop());
            engine.send(new StandCommand.SetPalette(palette));
            engine.send(new StandCommand.Resize(size[0], size[1]));
            float[] yaws = options.posterYaw() == null
                    ? new float[] {0f, 90f, 180f, 270f}
                    : new float[] {parseFloat(options.posterYaw(), 0f, "--yaw")};
            float pitch = parseFloat(options.posterPitch(), StandOrbitPose.CANONICAL_PITCH_DEG, "--pitch");
            float roll = parseFloat(options.posterRoll(), 0f, "--roll");
            float zoom = parseFloat(options.posterZoom(), 1f, "--zoom");
            List<PosterFrame> frames = new ArrayList<>();
            for (float yaw : yaws) {
                StandOrbitPose pose = StandOrbitPose.fromYawPitchRoll(yaw, pitch, roll);
                if (zoom != 1f) {
                    pose = pose.zoom((float) Math.log(zoom));
                }
                engine.send(new StandCommand.Snapshot(pose));
                PosterFrame frame = listener.frames.poll(30, TimeUnit.SECONDS);
                if (frame == null) {
                    break;
                }
                frames.add(frame);
            }
            engine.close();
            if (frames.isEmpty()) {
                err.println("Рендер не выдал кадр" + (listener.error == null ? "" : ": " + listener.error));
                return 1;
            }
            PosterFrame first = frames.get(0);
            BufferedImage image = new BufferedImage(first.width, first.height, BufferedImage.TYPE_INT_RGB);
            image.setRGB(0, 0, first.width, first.height, first.argb, 0, first.width);
            File file = new File(options.posterPath());
            ImageIO.write(image, "png", file);
            out.println("Poster written: " + file.getAbsolutePath() + " (" + first.width + "x" + first.height + ")");
            StringBuilder report = new StringBuilder();
            boolean colorsOk = checkColors(geometry, frames, palette, out, report, yaws.length > 1);
            if (options.posterReport() != null) {
                Files.writeString(Path.of(options.posterReport()), report.toString());
            }
            if (!colorsOk) {
                err.println("Цвет вырезов не совпал с выбранным — см. строки FAIL выше.");
            }
            return colorsOk ? 0 : 1;
        } catch (Exception ex) {
            err.println("Не удалось построить постер: " + ex);
            return 1;
        }
    }

    /** true, если каждый вырез виден хотя бы на одном ракурсе (если ракурсов несколько) и его цвет в допуске. */
    private static boolean checkColors(StandGeometry geometry, List<PosterFrame> frames, int[] palette,
                                       PrintStream out, StringBuilder report, boolean severalViews) {
        int checked = 0;
        int passed = 0;
        int failed = 0;
        for (int id = 2; id < StandGeometry.ID_COUNT; id++) {
            if (palette[id] == 0 || !geometry.hasPartId(id)) {
                continue;
            }
            List<Integer> reds = new ArrayList<>();
            List<Integer> greens = new ArrayList<>();
            List<Integer> blues = new ArrayList<>();
            for (PosterFrame frame : frames) {
                for (int y = 2; y < frame.height - 2; y++) {
                    for (int x = 2; x < frame.width - 2; x++) {
                        if ((frame.ids[y * frame.width + x] & 0xFF) != id || !interior(frame.ids, frame.width, x, y, id)) {
                            continue;
                        }
                        int pixel = frame.argb[y * frame.width + x];
                        reds.add((pixel >> 16) & 0xFF);
                        greens.add((pixel >> 8) & 0xFF);
                        blues.add(pixel & 0xFF);
                    }
                }
            }
            String name = "id " + id + " (" + StandRenderViewState.describe(id) + ")";
            if (reds.isEmpty()) {
                if (severalViews) {
                    failed++;
                    line(out, report, name + ": FAIL — не виден ни на одном ракурсе");
                } else {
                    line(out, report, name + ": пропущен (не виден на этом ракурсе)");
                }
                continue;
            }
            checked++;
            int expectedRed = (palette[id] >> 16) & 0xFF;
            int expectedGreen = (palette[id] >> 8) & 0xFF;
            int expectedBlue = palette[id] & 0xFF;
            int red = median(reds);
            int green = median(greens);
            int blue = median(blues);
            boolean ok = Math.abs(red - expectedRed) <= 6 && Math.abs(green - expectedGreen) <= 6
                    && Math.abs(blue - expectedBlue) <= 6;
            if (ok) {
                passed++;
            } else {
                failed++;
            }
            line(out, report, name + ": " + hex(expectedRed, expectedGreen, expectedBlue) + " → "
                    + hex(red, green, blue) + (ok ? " OK" : " FAIL"));
        }
        line(out, report, "Color check: " + passed + "/" + checked + " OK");
        return failed == 0;
    }

    private static boolean interior(int[] ids, int width, int x, int y, int id) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                if ((ids[(y + dy) * width + x + dx] & 0xFF) != id) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int median(List<Integer> values) {
        int[] sorted = new int[values.size()];
        for (int i = 0; i < sorted.length; i++) {
            sorted[i] = values.get(i);
        }
        Arrays.sort(sorted);
        return sorted[sorted.length / 2];
    }

    private static String hex(int red, int green, int blue) {
        return String.format(Locale.ROOT, "#%02X%02X%02X", red, green, blue);
    }

    private static void line(PrintStream out, StringBuilder report, String text) {
        out.println(text);
        report.append(text).append(System.lineSeparator());
    }

    private StandGeometry loadGeometry(CliOptions options) {
        if (options.testGeometry()) {
            return StandTestGeometry.create();
        }
        return new StandGeometryBinarySource().load();
    }

    private int[] loadPalette(CliOptions options) {
        if (options.posterColors() == null) {
            int[] palette = new int[StandGeometry.ID_COUNT];
            int[] cycle = {0x00F0FF, 0xCB11AB, 0xFCEE0A};
            for (int window = 1; window <= Assignment.WINDOW_COUNT; window++) {
                palette[StandGeometry.ID_WINDOW_FIRST + window - 1] = 0xFF000000 | cycle[(window - 1) % cycle.length];
            }
            palette[46] = 0xFF00F0FF;
            palette[47] = 0xFF007FFF;
            palette[48] = 0xFF7ED957;
            palette[49] = 0xFFFF6B00;
            return palette;
        }
        Path path = OutputPathResolver.resolve(options.posterColors());
        ColorStateRepository repository = new JsonColorStateRepository(path, paletteService);
        ColorSelectionService selection = new ColorSelectionService(repository, paletteService);
        ColorPickerController controller = new ColorPickerController(selection, paletteService,
                new AssignmentService(), selection.loadOrDefault());
        return StandRenderViewState.palette(controller.viewModel());
    }

    private static float parseFloat(String text, float fallback, String option) {
        if (text == null) {
            return fallback;
        }
        try {
            return Float.parseFloat(text.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Не число для " + option + ": " + text);
        }
    }

    private static int[] parseSize(String text) {
        if (text == null) {
            return new int[] {1210, 250};
        }
        String[] parts = text.toLowerCase(Locale.ROOT).split("x");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Размер задаётся как ШИРИНАxВЫСОТА, например 960x640: " + text);
        }
        int width = Integer.parseInt(parts[0].trim());
        int height = Integer.parseInt(parts[1].trim());
        if (width < 16 || height < 16 || width > 8192 || height > 8192) {
            throw new IllegalArgumentException("Размер вне 16..8192: " + text);
        }
        return new int[] {width, height};
    }

    private record PosterFrame(int[] argb, int[] ids, int width, int height) {
    }

    private static final class PosterListener implements StandEngineListener {
        final LinkedBlockingQueue<PosterFrame> frames = new LinkedBlockingQueue<>();
        volatile String error;

        @Override
        public void onFrame(int[] argb, int width, int height, int[] idBuffer) {
            if (idBuffer != null) {
                frames.add(new PosterFrame(argb, idBuffer, width, height));
            }
        }

        @Override
        public void onState(StandRotationState state) {
        }

        @Override
        public void onPick(int id, int x, int y) {
        }

        @Override
        public void onError(String message) {
            error = message;
        }
    }
}
