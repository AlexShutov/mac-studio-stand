package ru.macstudio.colorpicker.app;

/**
 * Образец ручной сборки зависимостей (composition root).
 *
 * <p>Единственное место, где создаются конкретные классы {@code data.*}.
 * В проекте эта логика находится в корневом {@code ColorPickerApp} (main);
 * здесь показан порядок связывания слоёв. Никаких DI-фреймворков и синглтонов.</p>
 *
 * <pre>
 * OutputPathResolver (data.storage)  →  Path target
 * JsonColorStateRepository (data.json) implements ColorStateRepository
 * BuiltInPaletteSource (data.palette) implements PaletteSource
 * PaletteService / ColorSelectionService (domain.service)
 * ColorPickerController (presentation.controller)
 * ColorPickerFrame (presentation.view) implements ColorPickerView
 * </pre>
 */
public final class CompositionRootExample {

    private CompositionRootExample() {
    }

    /*
    public static void start(CliOptions options) {
        Path target = new OutputPathResolver().resolve(options.out());

        ColorStateRepository repository = new JsonColorStateRepository(target);
        PaletteSource paletteSource = new BuiltInPaletteSource();

        PaletteService paletteService = new PaletteService(paletteSource);
        ColorSelectionService selection = new ColorSelectionService(repository, paletteService);

        LoadOutcome initial = selection.loadOrDefault();
        ColorPickerController controller = new ColorPickerController(selection, initial);

        SwingUtilities.invokeLater(() -> {
            ColorPickerFrame frame = new ColorPickerFrame(controller);
            controller.attachView(frame);
            frame.setVisible(true);
        });
    }
    */
}
