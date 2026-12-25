package ru.macstudio.colorpicker;

import javax.swing.SwingUtilities;
import java.nio.file.Path;
import java.nio.file.Paths;

import ru.macstudio.colorpicker.data.palette.BuiltInPaletteSource;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.service.PaletteService;

/**
 * Точка входа.
 * Без аргументов — GUI; --test — автономные проверки логики без GUI;
 * --out <файл|папка> — переопределить путь сохранения colors.json.
 */
public final class ColorPickerApp {
    public static final String VERSION = "1.0";

    private ColorPickerApp() {
    }

    public static void main(String[] args) {
        String outArg = null;
        boolean test = false;
        boolean help = false;
        boolean example = false;
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            switch (a) {
                case "--test", "--selftest" -> test = true;
                case "--example" -> example = true;
                case "--help", "-h" -> help = true;
                case "--out" -> {
                    if (i + 1 < args.length) {
                        outArg = args[++i];
                    } else {
                        System.err.println("Аргумент --out требует путь к файлу или папке");
                        help = true;
                    }
                }
                default -> {
                    if (a.startsWith("--out=")) {
                        outArg = a.substring("--out=".length());
                    } else {
                        System.err.println("Неизвестный аргумент: " + a);
                        help = true;
                    }
                }
            }
        }
        if (help) {
            printUsage();
            return;
        }
        if (test) {
            System.exit(SelfTest.run());
        }
        PaletteService paletteService = new PaletteService(new BuiltInPaletteSource());
        if (example) {
            Path examplePath = (outArg != null && !outArg.isBlank())
                    ? Paths.get(outArg.trim()).toAbsolutePath().normalize()
                    : Paths.get(System.getProperty("user.dir"), "colors.example.json").toAbsolutePath().normalize();
            ColorState st = new ColorState(paletteService.resolve(248, 38, 142));   // B1 Малина — основной
            st.addSelected(paletteService.resolve(140, 230, 255));                 // A1 Ледяной голубой
            st.addSelected(paletteService.resolve(255, 126, 74));                  // B2 Коралл
            st.addSelected(paletteService.resolve(150, 40, 210));                  // B6 Фиолетовый bloom
            try {
                Path saved = ColorStore.save(st, examplePath);
                System.out.println("Example written: " + saved + " (cycle: 3 colors, 44 windows)");
            } catch (Exception ex) {
                System.err.println("Не удалось записать пример: " + ex.getMessage());
                System.exit(1);
            }
            return;
        }

        Path outputPath = (outArg != null && !outArg.isBlank())
                ? ColorStore.normalizeTarget(Paths.get(outArg))
                : ColorStore.resolveOutputPath();

        ColorState state = null;
        boolean loadedExisting = false;
        String loadMessage = null;
        try {
            state = ColorStore.load(outputPath, paletteService);
            loadedExisting = state != null;
        } catch (Exception ex) {
            loadMessage = "Не удалось прочитать " + outputPath + ": " + ex.getMessage()
                    + " · используется цвет по умолчанию";
        }
        if (state == null) {
            state = new ColorState(paletteService.defaultColor());
        }

        try {
            UiTheme.setup();
        } catch (Throwable t) {
            System.err.println("Не удалось применить тему FlatLaf: " + t);
        }

        final ColorState initialState = state;
        final Path finalOutputPath = outputPath;
        final boolean finalLoaded = loadedExisting;
        final String finalMessage = loadMessage;
        final PaletteService finalPalette = paletteService;
        SwingUtilities.invokeLater(() -> {
            ColorPickerFrame frame = new ColorPickerFrame(initialState, finalPalette, finalOutputPath,
                    finalLoaded, finalMessage);
            frame.setVisible(true);
        });
    }

    private static void printUsage() {
        System.out.println("Color Picker " + VERSION + " — выбор цветов 44 окон подставки Mac Studio");
        System.out.println("Использование:");
        System.out.println("  java -jar color-picker.jar                 запустить GUI");
        System.out.println("  java -jar color-picker.jar --test          автономные проверки логики (без GUI)");
        System.out.println("  java -jar color-picker.jar --example       записать пример colors.example.json (3 цвета)");
        System.out.println("  java -jar color-picker.jar --out <путь>    сохранять в указанный .json или папку");
        System.out.println("Переменная окружения COLOR_PICKER_OUT задаёт путь сохранения вместо --out.");
        System.out.println("По умолчанию: <рабочая папка запуска>/colors.json");
    }
}
