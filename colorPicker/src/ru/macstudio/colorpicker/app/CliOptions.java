package ru.macstudio.colorpicker.app;

import java.util.ArrayList;
import java.util.List;

/** Разбор аргументов: --test/--selftest, --example, --out, --stand-poster, --stand-spike, --test-geometry, --help. */
public record CliOptions(boolean test, boolean example, boolean help, boolean standSpike, boolean testGeometry,
                         boolean posterNoBloom, String outArg, String posterPath, String posterSize,
                         String posterColors, String posterYaw, String posterPitch, String posterRoll,
                         String posterZoom, String posterReport, List<String> errors) {

    public CliOptions {
        outArg = orNull(outArg);
        posterPath = orNull(posterPath);
        posterSize = orNull(posterSize);
        posterColors = orNull(posterColors);
        posterYaw = orNull(posterYaw);
        posterPitch = orNull(posterPitch);
        posterRoll = orNull(posterRoll);
        posterZoom = orNull(posterZoom);
        posterReport = orNull(posterReport);
        errors = errors == null ? List.of() : List.copyOf(errors);
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    public static CliOptions parse(String[] args) {
        boolean test = false;
        boolean example = false;
        boolean help = false;
        boolean standSpike = false;
        boolean testGeometry = false;
        boolean posterNoBloom = false;
        String outArg = null;
        String posterPath = null;
        String posterSize = null;
        String posterColors = null;
        String posterYaw = null;
        String posterPitch = null;
        String posterRoll = null;
        String posterZoom = null;
        String posterReport = null;
        List<String> errors = new ArrayList<>();
        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                String a = args[i];
                switch (a) {
                    case "--test", "--selftest" -> test = true;
                    case "--example" -> example = true;
                    case "--stand-spike" -> standSpike = true;
                    case "--test-geometry" -> testGeometry = true;
                    case "--help", "-h" -> help = true;
                    case "--out" -> outArg = value(args, ++i, "--out", errors);
                    case "--stand-poster" -> posterPath = value(args, ++i, "--stand-poster", errors);
                    case "--size" -> posterSize = value(args, ++i, "--size", errors);
                    case "--colors" -> posterColors = value(args, ++i, "--colors", errors);
                    case "--yaw" -> posterYaw = value(args, ++i, "--yaw", errors);
                    case "--pitch" -> posterPitch = value(args, ++i, "--pitch", errors);
                    case "--roll" -> posterRoll = value(args, ++i, "--roll", errors);
                    case "--zoom" -> posterZoom = value(args, ++i, "--zoom", errors);
                    case "--report" -> posterReport = value(args, ++i, "--report", errors);
                    case "--no-bloom" -> posterNoBloom = true;
                    default -> {
                        if (a.startsWith("--out=")) {
                            outArg = a.substring("--out=".length());
                        } else if (a.startsWith("--stand-poster=")) {
                            posterPath = a.substring("--stand-poster=".length());
                        } else if (a.startsWith("--size=")) {
                            posterSize = a.substring("--size=".length());
                        } else if (a.startsWith("--pitch=")) {
                            posterPitch = a.substring("--pitch=".length());
                        } else if (a.startsWith("--roll=")) {
                            posterRoll = a.substring("--roll=".length());
                        } else if (a.startsWith("--zoom=")) {
                            posterZoom = a.substring("--zoom=".length());
                        } else {
                            errors.add("Неизвестный аргумент: " + a);
                        }
                    }
                }
            }
        }
        return new CliOptions(test, example, help, standSpike, testGeometry, posterNoBloom, outArg, posterPath,
                posterSize, posterColors, posterYaw, posterPitch, posterRoll, posterZoom, posterReport, errors);
    }

    private static String value(String[] args, int index, String option, List<String> errors) {
        if (index < args.length) {
            return args[index];
        }
        errors.add("Аргумент " + option + " требует значение");
        return null;
    }

    private static String orNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
