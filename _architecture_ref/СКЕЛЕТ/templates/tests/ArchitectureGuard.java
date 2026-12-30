package ru.macstudio.colorpicker.testing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Пример guard-теста архитектуры в стиле самописного SelfTest (без JUnit).
 * Проверяет запреты импортов из ARCHITECTURE.md по исходникам слоёв.
 *
 * <p>Использование в SelfTest.run(): вызвать {@link #violations(Path)} для корня
 * {@code src} и добавить проверку «violations.isEmpty()» в общий набор тестов.</p>
 */
public final class ArchitectureGuard {

    private ArchitectureGuard() {
    }

    public static List<String> violations(Path srcRoot) throws IOException {
        List<String> problems = new ArrayList<>();
        Path pkgRoot = srcRoot.resolve("ru").resolve("macstudio").resolve("colorpicker");
        if (!Files.isDirectory(pkgRoot)) {
            problems.add("Не найден корневой пакет: " + pkgRoot);
            return problems;
        }

        try (Stream<Path> files = Files.walk(pkgRoot)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String rel = pkgRoot.relativize(file).toString().replace('\\', '/');
                String source = Files.readString(file, StandardCharsets.UTF_8);
                boolean isDomain = rel.startsWith("domain/");
                boolean isData = rel.startsWith("data/");
                boolean isPresentation = rel.startsWith("presentation/");
                boolean isRootApp = !rel.contains("/") && rel.startsWith("ColorPickerApp");

                if (isDomain) {
                    forbid(problems, file, source, "import javax.swing.");
                    forbid(problems, file, source, "import java.awt.");
                    forbid(problems, file, source, "import com.formdev.");
                    forbid(problems, file, source, "import java.nio.file.");
                    forbid(problems, file, source, "import java.io.");
                    forbid(problems, file, source, "import ru.macstudio.colorpicker.data.");
                    forbid(problems, file, source, "import ru.macstudio.colorpicker.presentation.");
                }
                if (isData) {
                    forbid(problems, file, source, "import javax.swing.");
                    forbid(problems, file, source, "import java.awt.");
                    forbid(problems, file, source, "import com.formdev.");
                    forbid(problems, file, source, "import ru.macstudio.colorpicker.presentation.");
                }
                if (isPresentation) {
                    forbid(problems, file, source, "import ru.macstudio.colorpicker.data.");
                }
                if (isDomain || isData) {
                    // System.out/System.err допустимы только в CLI/точке входа
                    forbid(problems, file, source, "System.out.");
                    forbid(problems, file, source, "System.err.");
                }
                if (isRootApp) {
                    // корень — единственное место, где разрешены конкретные data-классы
                    continue;
                }
            }
        }
        return problems;
    }

    private static void forbid(List<String> problems, Path file, String source, String needle) {
        if (source.contains(needle)) {
            problems.add(pkgName(file) + ": запрещено '" + needle + "'");
        }
    }

    private static String pkgName(Path file) {
        return file.getFileName().toString();
    }
}
