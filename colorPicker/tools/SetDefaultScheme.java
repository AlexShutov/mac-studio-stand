import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import ru.macstudio.colorpicker.data.defaults.JsonDefaultColorSchemeSource;
import ru.macstudio.colorpicker.data.json.JsonColorStateRepository;
import ru.macstudio.colorpicker.data.palette.BuiltInPaletteSource;
import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.MainColorRole;
import ru.macstudio.colorpicker.domain.service.PaletteService;

/**
 * Задаёт фабричную схему цветов из файла colors.json приложения (выбранные пользователем роли и
 * цикл выбранных цветов) и записывает нормализованный ресурс assets/default_scheme.json.
 * Детерминированный вывод: роли в порядке MainColorRole, цикл в порядке списка, формат фиксирован.
 *
 * Usage: java -cp color-picker.jar tools/SetDefaultScheme.java <colors.json> [--out assets/default_scheme.json] [--name scheme]
 */
public final class SetDefaultScheme {
    private SetDefaultScheme() {
    }

    public static void main(String[] args) throws Exception {
        String input = null;
        String outPath = "assets/default_scheme.json";
        String name = "custom";
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--out" -> {
                    if (i + 1 >= args.length) {
                        fail("--out требует путь");
                    }
                    outPath = args[++i];
                }
                case "--name" -> {
                    if (i + 1 >= args.length) {
                        fail("--name требует значение");
                    }
                    name = args[++i];
                }
                default -> {
                    if (args[i].startsWith("--") || input != null) {
                        fail("неизвестный аргумент: " + args[i]);
                    }
                    input = args[i];
                }
            }
        }
        if (input == null) {
            fail("Usage: SetDefaultScheme <colors.json> [--out assets/default_scheme.json] [--name scheme]");
        }
        PaletteService paletteService = new PaletteService(new BuiltInPaletteSource(), new JsonDefaultColorSchemeSource());
        JsonColorStateRepository repository = new JsonColorStateRepository(Path.of(input), paletteService);
        Optional<ColorState> loaded;
        try {
            loaded = repository.load();
        } catch (StorageException ex) {
            fail("Не удалось прочитать " + input + ": " + ex.getMessage());
            return;
        }
        if (loaded.isEmpty()) {
            fail("Файл не найден или не содержит схемы цветов: " + input);
        }
        ColorState state = loaded.get();
        String json = renderJson(name, state);
        Path out = Path.of(outPath);
        try {
            if (out.getParent() != null) {
                Files.createDirectories(out.getParent());
            }
            Files.writeString(out, json, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            fail("Не удалось записать " + outPath + ": " + ex.getMessage());
        }
        System.out.println("Default scheme written: " + out.toAbsolutePath());
        for (MainColorRole role : MainColorRole.values()) {
            AppColor color = state.getMainColor(role);
            System.out.println("  " + role.code() + " " + role.glyph() + " " + role.title() + " = "
                    + color.hex() + " rgb(" + color.r + "," + color.g + "," + color.b + ")");
        }
        List<AppColor> cycle = state.getSelectedColors();
        System.out.println("  cycle: " + cycle.size() + " colors");
        for (int i = 0; i < cycle.size(); i++) {
            AppColor color = cycle.get(i);
            System.out.println("    " + (i + 1) + ") " + color.hex() + " rgb(" + color.r + "," + color.g + ","
                    + color.b + ")");
        }
    }

    private static String renderJson(String name, ColorState state) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"name\": \"").append(escape(name)).append("\",\n");
        sb.append("  \"description\": \"Фабричная схема цветов приложения: роли и цикл выбранных цветов\",\n");
        sb.append("  \"main_colors\": [\n");
        MainColorRole[] roles = MainColorRole.values();
        for (int i = 0; i < roles.length; i++) {
            MainColorRole role = roles[i];
            AppColor color = state.getMainColor(role);
            sb.append("    {\n");
            sb.append("      \"role\": \"").append(role.code()).append("\",\n");
            sb.append("      \"role_name\": \"").append(escape(role.title())).append("\",\n");
            sb.append("      \"glyph\": \"").append(escape(role.glyph())).append("\",\n");
            sb.append("      \"hex\": \"").append(color.hex()).append("\",\n");
            sb.append("      \"rgb\": [").append(color.r).append(", ").append(color.g).append(", ")
                    .append(color.b).append("]\n");
            sb.append(i + 1 < roles.length ? "    },\n" : "    }\n");
        }
        sb.append("  ],\n");
        sb.append("  \"selected_colors\": [\n");
        List<AppColor> cycle = state.getSelectedColors();
        for (int i = 0; i < cycle.size(); i++) {
            AppColor color = cycle.get(i);
            sb.append("    {\n");
            sb.append("      \"hex\": \"").append(color.hex()).append("\",\n");
            sb.append("      \"rgb\": [").append(color.r).append(", ").append(color.g).append(", ")
                    .append(color.b).append("]\n");
            sb.append(i + 1 < cycle.size() ? "    },\n" : "    }\n");
        }
        sb.append("  ]\n");
        sb.append("}\n");
        return sb.toString();
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static void fail(String message) {
        System.err.println("SetDefaultScheme: " + message);
        System.exit(2);
    }
}
