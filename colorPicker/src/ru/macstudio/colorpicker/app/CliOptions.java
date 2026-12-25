package ru.macstudio.colorpicker.app;

import java.util.ArrayList;
import java.util.List;

/** Разбор аргументов командной строки: --test/--selftest, --example, --out, --help. */
public record CliOptions(boolean test, boolean example, boolean help, String outArg, List<String> errors) {

    public CliOptions {
        outArg = outArg == null ? null : outArg;
        errors = errors == null ? List.of() : List.copyOf(errors);
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    public static CliOptions parse(String[] args) {
        boolean test = false;
        boolean example = false;
        boolean help = false;
        String outArg = null;
        List<String> errors = new ArrayList<>();
        if (args != null) {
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
                            errors.add("Аргумент --out требует путь к файлу или папке");
                        }
                    }
                    default -> {
                        if (a.startsWith("--out=")) {
                            outArg = a.substring("--out=".length());
                        } else {
                            errors.add("Неизвестный аргумент: " + a);
                        }
                    }
                }
            }
        }
        return new CliOptions(test, example, help, outArg, errors);
    }
}
