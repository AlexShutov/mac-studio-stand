package ru.macstudio.colorpicker;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import ru.macstudio.colorpicker.app.CliOptions;
import ru.macstudio.colorpicker.app.CliRunner;
import ru.macstudio.colorpicker.data.asset.PropertiesStandControlsMetricsSource;
import ru.macstudio.colorpicker.data.asset.StandGeometryBinarySource;
import ru.macstudio.colorpicker.data.defaults.JsonDefaultColorSchemeSource;
import ru.macstudio.colorpicker.data.input.HidSpaceMouseSource;
import ru.macstudio.colorpicker.data.json.JsonColorStateRepository;
import ru.macstudio.colorpicker.data.palette.BuiltInPaletteSource;
import ru.macstudio.colorpicker.data.storage.OutputPathResolver;
import ru.macstudio.colorpicker.data.storage.PreferencesDockStateRepository;
import ru.macstudio.colorpicker.data.storage.PreferencesThemeRepository;
import ru.macstudio.colorpicker.data.theme.PropertiesThemeSource;
import ru.macstudio.colorpicker.domain.exception.StandControlsMetricsException;
import ru.macstudio.colorpicker.domain.exception.StandGeometryException;
import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;
import ru.macstudio.colorpicker.domain.port.SpaceMouseSource;
import ru.macstudio.colorpicker.domain.service.AssignmentService;
import ru.macstudio.colorpicker.domain.service.ColorSelectionService;
import ru.macstudio.colorpicker.domain.service.PaletteService;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.StatusMessage;
import ru.macstudio.colorpicker.presentation.controller.ThemeController;
import ru.macstudio.colorpicker.presentation.view.AppIconFactory;
import ru.macstudio.colorpicker.presentation.view.ColorPickerFrame;
import ru.macstudio.colorpicker.testing.SelfTest;

/**
 * Тонкий composition root: разбор CLI, ручная сборка зависимостей слоёв
 * (data → domain → presentation) и запуск GUI в EDT. Единственный класс в корневом пакете.
 */
public final class ColorPickerApp {
    public static final String VERSION = CliRunner.VERSION;

    private ColorPickerApp() {
    }

    public static void main(String[] args) {
        // Разбор аргументов чистый (без AWT), поэтому делаем его до любых свойств/иконки/сервисов:
        // в режиме --test headless и UIElement должны быть выставлены до первой инициализации AWT/Swing.
        CliOptions options = CliOptions.parse(args);
        if (options.test()) {
            SelfTest.enableHeadlessMode();
        } else {
            // macOS: Cmd+Q/выход из Dock проходят через WINDOW_CLOSING (как красная кнопка), а не System.exit
            // напрямую; имя в строке меню. Оба свойства читаются при инициализации AWT — только до него.
            System.setProperty("apple.eawt.quitStrategy", "CLOSE_ALL_WINDOWS");
            System.setProperty("apple.awt.application.name", "Mac Studio Color Picker");
            if (isMacOs()) {
                String dockIcon = prepareMacDockIcon();
                if (dockIcon != null) {
                    System.setProperty("apple.awt.application.icon", dockIcon);
                }
            }
        }
        PaletteService paletteService = new PaletteService(new BuiltInPaletteSource(),
                new JsonDefaultColorSchemeSource());
        ThemeController themeController = new ThemeController(new PropertiesThemeSource(),
                new PreferencesThemeRepository());
        StandControlsMetrics controlsMetrics = loadStandControlsMetrics();
        Integer cliExit = new CliRunner(paletteService, themeController, controlsMetrics)
                .run(options, System.out, System.err);
        if (cliExit != null) {
            System.exit(cliExit);
        }

        Path outputPath = OutputPathResolver.resolve(options.outArg());
        ColorStateRepository repository = new JsonColorStateRepository(outputPath, paletteService);
        ColorSelectionService selection = new ColorSelectionService(repository, paletteService);
        ColorSelectionService.LoadResult load = selection.loadOrDefault();
        AssignmentService assignmentService = new AssignmentService();
        ColorPickerController controller = new ColorPickerController(selection, paletteService, assignmentService, load);

        SwingUtilities.invokeLater(() -> {
            themeController.applyStartup(options.themeArg());
            for (String warning : themeController.warnings()) {
                System.err.println("Тема: " + warning);
            }
            SpaceMouseSource spaceMouse = new HidSpaceMouseSource();
            ColorPickerFrame frame = new ColorPickerFrame(controller, loadStandGeometry(),
                    new PreferencesDockStateRepository(), () -> System.exit(0), spaceMouse, themeController,
                    controlsMetrics);
            controller.attachView(frame);
            java.util.List<String> warnings = themeController.warnings();
            if (!warnings.isEmpty()) {
                frame.showStatus(StatusMessage.warn(warnings.get(0)));
            }
            frame.setVisible(true);
        });
    }

    /** Признак macOS по системному свойству ОС. */
    public static boolean isMacOs() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("mac");
    }

    /**
     * Готовит файл иконки Dock из ресурса «вид модели сбоку» (как иконка внутри приложения:
     * шапка/окна/диалоги) для свойства {@code apple.awt.application.icon}, которое AWT читает
     * только до инициализации. Возвращает абсолютный путь временного PNG или null при сбое.
     */
    public static String prepareMacDockIcon() {
        try (InputStream in = ColorPickerApp.class.getResourceAsStream(AppIconFactory.MASTER_RESOURCE)) {
            if (in == null) {
                return null;
            }
            Path file = Files.createTempFile("macstudio-colorpicker-icon-", ".png");
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            file.toFile().deleteOnExit();
            return file.toAbsolutePath().toString();
        } catch (IOException | RuntimeException ex) {
            return null;
        }
    }

    /** Параметры панели из ресурса; при ошибке — значения по умолчанию и предупреждение в stderr. */
    private static StandControlsMetrics loadStandControlsMetrics() {
        try {
            return new PropertiesStandControlsMetricsSource().load();
        } catch (StandControlsMetricsException ex) {
            System.err.println("Параметры панели: " + ex.getMessage()
                    + " — используются значения по умолчанию");
            return StandControlsMetrics.defaults();
        }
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
