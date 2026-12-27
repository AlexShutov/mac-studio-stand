package ru.macstudio.colorpicker.data.storage;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

/**
 * Выбор пути сохранения colors.json: аргумент {@code --out}, переменная окружения
 * {@code COLOR_PICKER_OUT}, рабочая папка запуска. Файл — если путь кончается на .json,
 * иначе папка, внутри которой создаётся colors.json.
 */
public final class OutputPathResolver {

    private OutputPathResolver() {
    }

    /** Путь сохранения с учётом аргумента CLI (--out) или окружения/рабочей папки. */
    public static Path resolve(String outArg) {
        if (outArg != null && !outArg.isBlank()) {
            return normalizeTarget(Paths.get(outArg.trim()));
        }
        return resolveDefault();
    }

    /**
     * Путь по умолчанию:
     * 1) COLOR_PICKER_OUT (полный путь к .json-файлу либо к папке — тогда внутри colors.json);
     * 2) <рабочая папка запуска>/colors.json.
     */
    public static Path resolveDefault() {
        String env = System.getenv("COLOR_PICKER_OUT");
        if (env != null && !env.isBlank()) {
            return normalizeTarget(Paths.get(env.trim()));
        }
        return Paths.get(System.getProperty("user.dir"), "colors.json").toAbsolutePath().normalize();
    }

    /** Если путь заканчивается на .json — это файл; иначе это папка, в которой создаётся colors.json. */
    public static Path normalizeTarget(Path target) {
        Path abs = target.toAbsolutePath().normalize();
        String name = abs.getFileName() == null ? "" : abs.getFileName().toString();
        if (name.toLowerCase(Locale.ROOT).endsWith(".json")) {
            return abs;
        }
        return abs.resolve("colors.json");
    }

    /** Путь для режима --example: --out трактуется как путь к файлу, по умолчанию colors.example.json. */
    public static Path resolveExample(String outArg) {
        if (outArg != null && !outArg.isBlank()) {
            return Paths.get(outArg.trim()).toAbsolutePath().normalize();
        }
        return Paths.get(System.getProperty("user.dir"), "colors.example.json").toAbsolutePath().normalize();
    }
}
