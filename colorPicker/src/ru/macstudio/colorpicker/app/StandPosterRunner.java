package ru.macstudio.colorpicker.app;

import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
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
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StandRotationState;
import ru.macstudio.colorpicker.presentation.render.StandEngineListener;
import ru.macstudio.colorpicker.presentation.render.StandRenderEngine;

/** CLI-режим --stand-poster: один кадр рендера в PNG, без окна. */
public final class StandPosterRunner {
    private final PaletteService paletteService;

    public StandPosterRunner(PaletteService paletteService) {
        this.paletteService = paletteService;
    }

    public int run(CliOptions options, PrintStream out, PrintStream err) {
        PosterListener listener = new PosterListener();
        try {
            int[] size = parseSize(options.posterSize());
            float yaw = options.posterYaw() == null ? 0f : Float.parseFloat(options.posterYaw());
            StandRenderEngine engine = new StandRenderEngine(loadGeometry(options), listener);
            if (!GraphicsEnvironment.isHeadless()) {
                SwingUtilities.invokeAndWait(() -> Toolkit.getDefaultToolkit());
            }
            engine.start();
            engine.send(new StandCommand.Stop());
            engine.send(new StandCommand.SetPalette(loadPalette(options)));
            engine.send(new StandCommand.Resize(size[0], size[1]));
            engine.send(new StandCommand.Snapshot(yaw));
            boolean delivered = listener.latch.await(60, TimeUnit.SECONDS);
            engine.close();
            if (!delivered || listener.frame == null) {
                err.println("Рендер не выдал кадр" + (listener.error == null ? "" : ": " + listener.error));
                return 1;
            }
            BufferedImage image = new BufferedImage(listener.width, listener.height, BufferedImage.TYPE_INT_RGB);
            image.setRGB(0, 0, listener.width, listener.height, listener.frame, 0, listener.width);
            File file = new File(options.posterPath());
            ImageIO.write(image, "png", file);
            out.println("Poster written: " + file.getAbsolutePath() + " (" + listener.width + "x" + listener.height + ")");
            return 0;
        } catch (Exception ex) {
            err.println("Не удалось построить постер: " + ex);
            return 1;
        }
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

    private static final class PosterListener implements StandEngineListener {
        final CountDownLatch latch = new CountDownLatch(1);
        volatile int[] frame;
        volatile int[] ids;
        volatile int width;
        volatile int height;
        volatile String error;

        @Override
        public void onFrame(int[] argb, int width, int height, int[] idBuffer) {
            if (idBuffer == null) {
                return;
            }
            this.frame = argb;
            this.ids = idBuffer;
            this.width = width;
            this.height = height;
            latch.countDown();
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
            latch.countDown();
        }
    }
}
