package ru.macstudio.colorpicker.app;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.EnumMap;

import ru.macstudio.colorpicker.data.json.JsonColorStateRepository;
import ru.macstudio.colorpicker.data.storage.OutputPathResolver;
import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.MainColorRole;
import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;
import ru.macstudio.colorpicker.domain.service.PaletteService;
import ru.macstudio.colorpicker.presentation.controller.ThemeController;
import ru.macstudio.colorpicker.presentation.theme.SceneTheme;
import ru.macstudio.colorpicker.testing.SelfTest;

/**
 * Выполнение CLI-режимов без Swing: --help/ошибки, --test, --example.
 * Возвращает код выхода CLI или null, если нужно запускать GUI.
 */
public final class CliRunner {
    public static final String VERSION = "1.0";

    private final PaletteService paletteService;
    private final ThemeController themeController;
    private final StandControlsMetrics controlsMetrics;

    public CliRunner(PaletteService paletteService) {
        this(paletteService, null, StandControlsMetrics.defaults());
    }

    public CliRunner(PaletteService paletteService, ThemeController themeController) {
        this(paletteService, themeController, StandControlsMetrics.defaults());
    }

    public CliRunner(PaletteService paletteService, ThemeController themeController,
                     StandControlsMetrics controlsMetrics) {
        if (paletteService == null) {
            throw new IllegalArgumentException("Сервис палитры не задан");
        }
        this.paletteService = paletteService;
        this.themeController = themeController;
        this.controlsMetrics = controlsMetrics == null ? StandControlsMetrics.defaults() : controlsMetrics;
    }

    /** Код выхода для CLI-режима; null означает обычный запуск GUI. */
    public Integer run(CliOptions options, PrintStream out, PrintStream err) {
        if (options == null) {
            printUsage(out);
            return 0;
        }
        if (options.help() || options.hasErrors()) {
            for (String error : options.errors()) {
                err.println(error);
            }
            printUsage(out);
            return 0;
        }
        if (options.test()) {
            SelfTest.enableHeadlessMode();
            return SelfTest.run();
        }
        if (options.example()) {
            return writeExample(options.outArg(), out, err);
        }
        if (options.posterPath() != null) {
            SceneTheme sceneTheme = SceneTheme.defaults();
            if (themeController != null) {
                sceneTheme = themeController.resolvePosterTheme(options.themeArg());
                for (String warning : themeController.warnings()) {
                    err.println("Тема: " + warning);
                }
            }
            return new StandPosterRunner(paletteService, sceneTheme, controlsMetrics).run(options, out, err);
        }
        if (options.spaceMouseProbe()) {
            return new SpaceMouseProbeRunner().run(options, out, err);
        }
        return null;
    }

    private int writeExample(String outArg, PrintStream out, PrintStream err) {
        Path examplePath = OutputPathResolver.resolveExample(outArg);
        ColorState st = defaultExampleState();
        ColorStateRepository repository = new JsonColorStateRepository(examplePath, paletteService);
        try {
            repository.save(st);
            out.println("Example written: " + repository.locationDescription()
                    + " (main roles: 5, cycle: " + st.getSelectedColors().size() + " colors, 44 windows)");
            return 0;
        } catch (StorageException ex) {
            err.println("Не удалось записать пример: " + ex.getMessage());
            return 1;
        }
    }

    private ColorState defaultExampleState() {
        if (paletteService.defaultScheme() != null) {
            return paletteService.defaultScheme().createState();
        }
        EnumMap<MainColorRole, AppColor> main = new EnumMap<>(MainColorRole.class);
        main.put(MainColorRole.BACKLIGHT, paletteService.resolve(0, 240, 255));            // A2 Кибер-циан
        main.put(MainColorRole.INFINITY, paletteService.resolve(0, 240, 255));             // A2 Кибер-циан
        main.put(MainColorRole.CLOSED_DOUBLE_INTEGRAL, paletteService.resolve(0, 127, 255)); // C1 Лазурный
        main.put(MainColorRole.LAPLACIAN, paletteService.resolve(126, 217, 87));           // D1 Весенняя зелень
        main.put(MainColorRole.PARTIAL_DERIVATIVE, paletteService.resolve(255, 107, 0));   // A6 Неон оранжевый
        ColorState st = new ColorState(main);
        st.addSelected(paletteService.resolve(0, 240, 255));                  // A2 Кибер-циан
        st.addSelected(paletteService.resolve(203, 17, 171));                 // B2 Маджента WB
        st.addSelected(paletteService.resolve(252, 238, 10));                 // A1 Неон жёлтый
        return st;
    }

    public static void printUsage(PrintStream out) {
        out.println("Color Picker " + VERSION + " — выбор цветов 44 окон подставки Mac Studio");
        out.println("Использование:");
        out.println("  java -jar color-picker.jar                 запустить GUI");
        out.println("  java -jar color-picker.jar --test          автономные проверки логики (без GUI)");
        out.println("  java -jar color-picker.jar --example       записать пример colors.example.json (5 ролей и 3 цвета цикла)");
        out.println("  java -jar color-picker.jar --out <путь>    сохранять в указанный .json или папку");
        out.println("  java -jar color-picker.jar --theme <id>    тема интерфейса и 3D: wildberries (по умолчанию), dark");
        out.println("  java -jar color-picker.jar --theme=<id>    то же в форме --theme=id");
        out.println("  java -jar color-picker.jar --stand-poster <png> [--size ШxВ] [--colors colors.json] [--yaw град]");
        out.println("      [--pitch град] [--roll град] [--zoom множитель] [--no-bloom] [--transparent] [--report файл]");
        out.println("      [--ui-controls H|V]                нарисовать GL-панель кнопок (форс ориентации H или V)");
        out.println("                                             кадр рендера подставки без GUI (по умолчанию --size 1210x250, pitch 15, zoom 1;");
        out.println("                                             --transparent — ARGB с прозрачным фоном и без стола для иконок)");
        out.println("  java -jar color-picker.jar --spacemouse-probe [секунды]  перечислить HID и живые оси SpaceMouse без GUI");
        out.println("Переменная окружения COLOR_PICKER_OUT задаёт путь сохранения вместо --out.");
        out.println("По умолчанию: <рабочая папка запуска>/colors.json");
    }
}
