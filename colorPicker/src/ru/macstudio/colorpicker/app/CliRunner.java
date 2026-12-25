package ru.macstudio.colorpicker.app;

import java.io.PrintStream;
import java.nio.file.Path;

import ru.macstudio.colorpicker.data.json.JsonColorStateRepository;
import ru.macstudio.colorpicker.data.storage.OutputPathResolver;
import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;
import ru.macstudio.colorpicker.domain.service.PaletteService;
import ru.macstudio.colorpicker.testing.SelfTest;

/**
 * Выполнение CLI-режимов без Swing: --help/ошибки, --test, --example.
 * Возвращает код выхода CLI или null, если нужно запускать GUI.
 */
public final class CliRunner {
    public static final String VERSION = "1.0";

    private final PaletteService paletteService;

    public CliRunner(PaletteService paletteService) {
        if (paletteService == null) {
            throw new IllegalArgumentException("Сервис палитры не задан");
        }
        this.paletteService = paletteService;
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
            return SelfTest.run();
        }
        if (options.example()) {
            return writeExample(options.outArg(), out, err);
        }
        return null;
    }

    private int writeExample(String outArg, PrintStream out, PrintStream err) {
        Path examplePath = OutputPathResolver.resolveExample(outArg);
        ColorState st = new ColorState(paletteService.resolve(248, 38, 142));   // B1 Малина — основной
        st.addSelected(paletteService.resolve(140, 230, 255));                 // A1 Ледяной голубой
        st.addSelected(paletteService.resolve(255, 126, 74));                  // B2 Коралл
        st.addSelected(paletteService.resolve(150, 40, 210));                  // B6 Фиолетовый bloom
        ColorStateRepository repository = new JsonColorStateRepository(examplePath, paletteService);
        try {
            repository.save(st);
            out.println("Example written: " + repository.locationDescription() + " (cycle: 3 colors, 44 windows)");
            return 0;
        } catch (StorageException ex) {
            err.println("Не удалось записать пример: " + ex.getMessage());
            return 1;
        }
    }

    public static void printUsage(PrintStream out) {
        out.println("Color Picker " + VERSION + " — выбор цветов 44 окон подставки Mac Studio");
        out.println("Использование:");
        out.println("  java -jar color-picker.jar                 запустить GUI");
        out.println("  java -jar color-picker.jar --test          автономные проверки логики (без GUI)");
        out.println("  java -jar color-picker.jar --example       записать пример colors.example.json (3 цвета)");
        out.println("  java -jar color-picker.jar --out <путь>    сохранять в указанный .json или папку");
        out.println("Переменная окружения COLOR_PICKER_OUT задаёт путь сохранения вместо --out.");
        out.println("По умолчанию: <рабочая папка запуска>/colors.json");
    }
}
