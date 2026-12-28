package ru.macstudio.colorpicker;

import javax.swing.SwingUtilities;
import java.nio.file.Path;

import ru.macstudio.colorpicker.app.CliOptions;
import ru.macstudio.colorpicker.app.CliRunner;
import ru.macstudio.colorpicker.data.asset.StandGeometryBinarySource;
import ru.macstudio.colorpicker.data.input.HidSpaceMouseSource;
import ru.macstudio.colorpicker.data.json.JsonColorStateRepository;
import ru.macstudio.colorpicker.data.palette.BuiltInPaletteSource;
import ru.macstudio.colorpicker.data.storage.OutputPathResolver;
import ru.macstudio.colorpicker.data.storage.PreferencesDockStateRepository;
import ru.macstudio.colorpicker.domain.exception.StandGeometryException;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;
import ru.macstudio.colorpicker.domain.port.SpaceMouseSource;
import ru.macstudio.colorpicker.domain.service.AssignmentService;
import ru.macstudio.colorpicker.domain.service.ColorSelectionService;
import ru.macstudio.colorpicker.domain.service.PaletteService;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.ColorPickerFrame;

/**
 * Тонкий composition root: разбор CLI, ручная сборка зависимостей слоёв
 * (data → domain → presentation) и запуск GUI в EDT. Единственный класс в корневом пакете.
 */
public final class ColorPickerApp {
    public static final String VERSION = CliRunner.VERSION;

    private ColorPickerApp() {
    }

    public static void main(String[] args) {
        // macOS: Cmd+Q/выход из Dock проходят через WINDOW_CLOSING (как красная кнопка), а не System.exit
        // напрямую; имя в строке меню. Оба свойства читаются при инициализации AWT — только до него.
        System.setProperty("apple.eawt.quitStrategy", "CLOSE_ALL_WINDOWS");
        System.setProperty("apple.awt.application.name", "Mac Studio Color Picker");
        PaletteService paletteService = new PaletteService(new BuiltInPaletteSource());
        CliOptions options = CliOptions.parse(args);
        Integer cliExit = new CliRunner(paletteService).run(options, System.out, System.err);
        if (cliExit != null) {
            System.exit(cliExit);
        }

        Path outputPath = OutputPathResolver.resolve(options.outArg());
        ColorStateRepository repository = new JsonColorStateRepository(outputPath, paletteService);
        ColorSelectionService selection = new ColorSelectionService(repository, paletteService);
        ColorSelectionService.LoadResult load = selection.loadOrDefault();
        AssignmentService assignmentService = new AssignmentService();
        ColorPickerController controller = new ColorPickerController(selection, paletteService, assignmentService, load);

        try {
            UiTheme.setup();
        } catch (Throwable t) {
            System.err.println("Не удалось применить тему FlatLaf: " + t);
        }

        SwingUtilities.invokeLater(() -> {
            SpaceMouseSource spaceMouse = new HidSpaceMouseSource();
            ColorPickerFrame frame = new ColorPickerFrame(controller, loadStandGeometry(),
                    new PreferencesDockStateRepository(), () -> System.exit(0), spaceMouse);
            controller.attachView(frame);
            frame.setVisible(true);
        });
    }

    /** Геометрия подставки; null, если ассет недоступен — тогда панель покажет заглушку. */
    private static StandGeometry loadStandGeometry() {
        try {
            return new StandGeometryBinarySource().load();
        } catch (StandGeometryException ex) {
            System.err.println("Ассет визуализации недоступен: " + ex.getMessage());
            return null;
        }
    }
}
