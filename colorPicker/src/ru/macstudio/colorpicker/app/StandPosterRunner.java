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
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.DefaultColorScheme;
import ru.macstudio.colorpicker.domain.model.MainColorRole;
import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;
import ru.macstudio.colorpicker.domain.service.AssignmentService;
import ru.macstudio.colorpicker.domain.service.ColorSelectionService;
import ru.macstudio.colorpicker.domain.service.PaletteService;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.StandCommand;
import ru.macstudio.colorpicker.presentation.controller.StandControlsLayoutState;
import ru.macstudio.colorpicker.presentation.controller.StandOrbitPose;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StandRotationState;
import ru.macstudio.colorpicker.presentation.render.StandEngineListener;
import ru.macstudio.colorpicker.presentation.render.StandRenderEngine;
import ru.macstudio.colorpicker.presentation.theme.SceneTheme;

/** CLI-режим --stand-poster: кадры рендера в PNG и отчёт о цвете вырезов, без окна. */
public final class StandPosterRunner {
    private final PaletteService paletteService;
    private final SceneTheme sceneTheme;
    private final StandControlsMetrics controlsMetrics;

    public StandPosterRunner(PaletteService paletteService) {
        this(paletteService, SceneTheme.defaults(), StandControlsMetrics.defaults());
    }

    public StandPosterRunner(PaletteService paletteService, SceneTheme sceneTheme) {
        this(paletteService, sceneTheme, StandControlsMetrics.defaults());
    }

    public StandPosterRunner(PaletteService paletteService, SceneTheme sceneTheme,
                             StandControlsMetrics controlsMetrics) {
        this.paletteService = paletteService;
        this.sceneTheme = sceneTheme == null ? SceneTheme.defaults() : sceneTheme;
        this.controlsMetrics = controlsMetrics == null ? StandControlsMetrics.defaults() : controlsMetrics;
    }

    public int run(CliOptions options, PrintStream out, PrintStream err) {
        PosterListener listener = new PosterListener();
        try {
            int[] size = parseSize(options.posterSize());
            int[] palette = loadPalette(options);
            StandGeometry geometry = loadGeometry(options);
            StandRenderEngine engine = new StandRenderEngine(geometry, listener, sceneTheme, false, controlsMetrics);
            engine.setBloomEnabled(!options.posterNoBloom());
            if (!GraphicsEnvironment.isHeadless()) {
                SwingUtilities.invokeAndWait(() -> Toolkit.getDefaultToolkit());
            }
            engine.start();
            engine.send(new StandCommand.Stop());
            engine.send(new StandCommand.SetPalette(palette));
            engine.send(new StandCommand.Resize(size[0], size[1]));
            if (options.uiControls() != null) {
                StandControlsLayoutState.Orientation orientation =
                        CliOptions.UI_CONTROLS_VERTICAL.equals(options.uiControls())
                                ? StandControlsLayoutState.Orientation.VERTICAL
                                : StandControlsLayoutState.Orientation.HORIZONTAL;
                StandControlsLayoutState layoutState = new StandControlsLayoutState(controlsMetrics);
                engine.send(new StandCommand.SetUiControlsLayout(
                        layoutState.layoutFor(orientation, size[0], size[1])));
                engine.send(StandCommand.SetUiStyle.fromUiTheme(controlsMetrics));
            }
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
            BufferedImage image = posterImage(first, options.posterTransparent());
            File file = new File(options.posterPath());
            ImageIO.write(image, "png", file);
            out.println("Poster written: " + file.getAbsolutePath() + " (" + first.width + "x" + first.height + ")");
            StringBuilder report = new StringBuilder();
            boolean clipOk = checkNoClip(frames, out, report);
            boolean colorsOk = checkColors(geometry, frames, palette, out, report, yaws.length > 1);
            if (options.posterReport() != null) {
                Files.writeString(Path.of(options.posterReport()), report.toString());
            }
            if (!clipOk) {
                err.println("Внутри окна или знака есть белый клиппинг (все каналы ≥ 250).");
            }
            if (!colorsOk) {
                err.println("Цвет вырезов не совпал с выбранным — см. строки FAIL выше.");
            }
            return colorsOk && clipOk ? 0 : 1;
        } catch (Exception ex) {
            err.println("Не удалось построить постер: " + ex);
            return 1;
        }
    }

    /**
     * Кадр постера: обычный непрозрачный RGB или ARGB с прозрачным фоном (id 0) и без
     * синтетического стола (id 63) для иконок приложения.
     */
    private static BufferedImage posterImage(PosterFrame frame, boolean transparent) {
        if (!transparent) {
            BufferedImage image = new BufferedImage(frame.width, frame.height, BufferedImage.TYPE_INT_RGB);
            image.setRGB(0, 0, frame.width, frame.height, frame.argb, 0, frame.width);
            return image;
        }
        BufferedImage image = new BufferedImage(frame.width, frame.height, BufferedImage.TYPE_INT_ARGB);
        int[] pixels = new int[frame.argb.length];
        for (int i = 0; i < pixels.length; i++) {
            int id = frame.ids[i] & 0xFF;
            int alpha = (id == 0 || id == StandGeometry.ID_TABLE) ? 0 : 255;
            pixels[i] = (alpha << 24) | (frame.argb[i] & 0x00FFFFFF);
        }
        image.setRGB(0, 0, frame.width, frame.height, pixels, 0, frame.width);
        return image;
    }

    /** Нет пикселя внутри окна или знака со всеми тремя каналами ≥ 250 (белый клиппинг). */
    private static boolean checkNoClip(List<PosterFrame> frames, PrintStream out, StringBuilder report) {
        int clipped = 0;
        for (PosterFrame frame : frames) {
            for (int i = 0; i < frame.argb.length; i++) {
                int id = frame.ids[i] & 0xFF;
                if (id < StandGeometry.ID_WINDOW_FIRST || id > StandGeometry.ID_SIGN_LAST) {
                    continue;
                }
                int pixel = frame.argb[i];
                int r = (pixel >> 16) & 0xFF;
                int g = (pixel >> 8) & 0xFF;
                int b = pixel & 0xFF;
                if (r >= 250 && g >= 250 && b >= 250) {
                    clipped++;
                }
            }
        }
        boolean ok = clipped == 0;
        line(out, report, "White clip check: " + (ok ? "OK (0 clipped pixels)" : "FAIL (" + clipped + " pixels)"));
        return ok;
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
            boolean rgbOk = Math.abs(red - expectedRed) <= 6 && Math.abs(green - expectedGreen) <= 6
                    && Math.abs(blue - expectedBlue) <= 6;
            String note = "";
            if (!rgbOk) {
                double[] expectedHsv = hsv(expectedRed, expectedGreen, expectedBlue);
                double[] actualHsv = hsv(red, green, blue);
                if (expectedHsv[1] >= 0.25 && expectedHsv[2] >= 0.20) {
                    double dh = Math.abs(expectedHsv[0] - actualHsv[0]);
                    dh = Math.min(dh, 360.0 - dh);
                    double dv = Math.abs(actualHsv[2] - expectedHsv[2]) / Math.max(expectedHsv[2], 1e-6);
                    if (dh <= 6.0 && dv <= 0.25) {
                        note = String.format(Locale.ROOT, " (тон %.1f°, яркость %+.0f%%)", dh,
                                (actualHsv[2] - expectedHsv[2]) / Math.max(expectedHsv[2], 1e-6) * 100.0);
                    }
                }
            }
            boolean ok = rgbOk || !note.isEmpty();
            if (ok) {
                passed++;
            } else {
                failed++;
            }
            line(out, report, name + ": " + hex(expectedRed, expectedGreen, expectedBlue) + " → "
                    + hex(red, green, blue) + (ok ? " OK" + note : " FAIL"));
        }
        line(out, report, "Color check: " + passed + "/" + checked + " OK");
        return failed == 0;
    }

    /** HSV: тон в градусах 0..360, насыщенность и яркость 0..1. */
    private static double[] hsv(int red, int green, int blue) {
        double r = red / 255.0;
        double g = green / 255.0;
        double b = blue / 255.0;
        double max = Math.max(r, Math.max(g, b));
        double min = Math.min(r, Math.min(g, b));
        double delta = max - min;
        double hue;
        if (delta < 1e-9) {
            hue = 0.0;
        } else if (max == r) {
            hue = 60.0 * (((g - b) / delta) % 6.0);
        } else if (max == g) {
            hue = 60.0 * ((b - r) / delta + 2.0);
        } else {
            hue = 60.0 * ((r - g) / delta + 4.0);
        }
        if (hue < 0.0) {
            hue += 360.0;
        }
        double saturation = max <= 1e-9 ? 0.0 : delta / max;
        return new double[] {hue, saturation, max};
    }

    /** Внутренний пиксель выреза: однородный блок 3×3 своего id (тонкие 5 мм штрихи знаков при сферической дистанции). */
    private static boolean interior(int[] ids, int width, int x, int y, int id) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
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
            DefaultColorScheme scheme = paletteService.defaultScheme();
            if (scheme != null) {
                return schemePalette(scheme.createState());
            }
            return schemePalette(new ColorState(paletteService.defaultColor()));
        }
        Path path = OutputPathResolver.resolve(options.posterColors());
        ColorStateRepository repository = new JsonColorStateRepository(path, paletteService);
        ColorSelectionService selection = new ColorSelectionService(repository, paletteService);
        ColorPickerController controller = new ColorPickerController(selection, paletteService,
                new AssignmentService(), selection.loadOrDefault());
        return StandRenderViewState.palette(controller.viewModel());
    }

    private static int[] schemePalette(ColorState state) {
        int[] palette = new int[StandGeometry.ID_COUNT];
        AppColor backlight = state.getMainColor(MainColorRole.BACKLIGHT);
        List<Assignment.Entry> entries = state.assignment();
        for (int window = 1; window <= Assignment.WINDOW_COUNT && window <= entries.size(); window++) {
            palette[StandGeometry.ID_WINDOW_FIRST + window - 1] = argb(entries.get(window - 1).color());
        }
        for (MainColorRole role : MainColorRole.values()) {
            int id = StandGeometry.signId(role);
            if (id > 0) {
                palette[id] = argb(state.getMainColor(role));
            }
        }
        palette[StandGeometry.ID_BACKLIGHT] = argb(backlight);
        return palette;
    }

    private static int argb(AppColor color) {
        return color == null ? 0 : 0xFF000000 | (color.r << 16) | (color.g << 8) | color.b;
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
