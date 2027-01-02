package ru.macstudio.colorpicker.app;

import java.util.ArrayList;
import java.util.List;

/** Разбор аргументов: --test/--selftest, --example, --out, --theme, --stand-poster, --ui-controls, --stand-spike, --test-geometry, --spacemouse-probe, --help. */
public record CliOptions(boolean test, boolean example, boolean help, boolean standSpike, boolean testGeometry,
                         boolean posterNoBloom, boolean posterTransparent, boolean spaceMouseProbe, String spaceMouseSeconds,
                         String outArg, String posterPath, String posterSize,
                         String posterColors, String posterYaw, String posterPitch, String posterRoll,
                         String posterZoom, String posterReport, String themeArg, String uiControls,
                         List<String> errors) {
    /** Флаг --ui-controls и его значения ориентации GL-панели кнопок. */
    public static final String UI_CONTROLS_OPTION = "--ui-controls";
    public static final String UI_CONTROLS_OPTION_PREFIX = UI_CONTROLS_OPTION + "=";
    public static final String UI_CONTROLS_HORIZONTAL = "H";
    public static final String UI_CONTROLS_VERTICAL = "V";
    private static final String OPTION_PREFIX = "--";
    private static final String ERROR_UI_CONTROLS_REQUIRED =
            "Аргумент " + UI_CONTROLS_OPTION + " требует значение H или V";
    private static final String ERROR_UI_CONTROLS_CHOICE =
            "Аргумент " + UI_CONTROLS_OPTION + " принимает H или V: ";

    public CliOptions {
        spaceMouseSeconds = orNull(spaceMouseSeconds);
        outArg = orNull(outArg);
        posterPath = orNull(posterPath);
        posterSize = orNull(posterSize);
        posterColors = orNull(posterColors);
        posterYaw = orNull(posterYaw);
        posterPitch = orNull(posterPitch);
        posterRoll = orNull(posterRoll);
        posterZoom = orNull(posterZoom);
        posterReport = orNull(posterReport);
        themeArg = orNull(themeArg);
        uiControls = orNull(uiControls);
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
        boolean posterTransparent = false;
        boolean spaceMouseProbe = false;
        String spaceMouseSeconds = null;
        String outArg = null;
        String posterPath = null;
        String posterSize = null;
        String posterColors = null;
        String posterYaw = null;
        String posterPitch = null;
        String posterRoll = null;
        String posterZoom = null;
        String posterReport = null;
        String themeArg = null;
        String uiControls = null;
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
                    case "--theme" -> themeArg = themeValue(args, ++i, errors);
                    case UI_CONTROLS_OPTION -> uiControls = uiControlsValue(args, ++i, errors);
                    case "--no-bloom" -> posterNoBloom = true;
                    case "--transparent" -> posterTransparent = true;
                    case "--spacemouse-probe" -> {
                        spaceMouseProbe = true;
                        if (i + 1 < args.length && isNumberToken(args[i + 1])) {
                            spaceMouseSeconds = args[++i];
                        }
                    }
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
                        } else if (a.startsWith("--theme=")) {
                            String id = a.substring("--theme=".length());
                            if (id.isBlank()) {
                                errors.add("Аргумент --theme= требует непустой id темы");
                            } else {
                                themeArg = id.trim();
                            }
                        } else if (a.startsWith(UI_CONTROLS_OPTION_PREFIX)) {
                            uiControls = normalizeUiControls(a.substring(UI_CONTROLS_OPTION_PREFIX.length()), errors);
                        } else if (a.startsWith("--spacemouse-probe=")) {
                            spaceMouseProbe = true;
                            spaceMouseSeconds = a.substring("--spacemouse-probe=".length());
                        } else {
                            errors.add("Неизвестный аргумент: " + a);
                        }
                    }
                }
            }
        }
        return new CliOptions(test, example, help, standSpike, testGeometry, posterNoBloom, posterTransparent,
                spaceMouseProbe, spaceMouseSeconds, outArg, posterPath, posterSize, posterColors, posterYaw, posterPitch,
                posterRoll, posterZoom, posterReport, themeArg, uiControls, errors);
    }

    private static boolean isNumberToken(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }
        boolean digit = false;
        boolean dot = false;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (Character.isDigit(c)) {
                digit = true;
            } else if ((c == '.' || c == ',') && !dot) {
                dot = true;
            } else {
                return false;
            }
        }
        return digit;
    }

    private static String uiControlsValue(String[] args, int index, List<String> errors) {
        if (index >= args.length) {
            errors.add(ERROR_UI_CONTROLS_REQUIRED);
            return null;
        }
        return normalizeUiControls(args[index], errors);
    }

    private static String normalizeUiControls(String raw, List<String> errors) {
        if (raw == null || raw.isBlank() || raw.startsWith(OPTION_PREFIX)) {
            errors.add(ERROR_UI_CONTROLS_REQUIRED);
            return null;
        }
        String value = raw.trim().toUpperCase(java.util.Locale.ROOT);
        if (UI_CONTROLS_HORIZONTAL.equals(value) || UI_CONTROLS_VERTICAL.equals(value)) {
            return value;
        }
        errors.add(ERROR_UI_CONTROLS_CHOICE + raw);
        return null;
    }

    private static String themeValue(String[] args, int index, List<String> errors) {
        if (index >= args.length) {
            errors.add("Аргумент --theme требует значение");
            return null;
        }
        String id = args[index];
        if (id == null || id.isBlank() || id.startsWith("--")) {
            errors.add("Аргумент --theme требует непустой id темы");
            return null;
        }
        return id.trim();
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
