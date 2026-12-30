package ru.macstudio.colorpicker.testing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Проверка архитектурных правил по исходникам: направления зависимостей слоёв,
 * один public top-level класс на файл, отсутствие wildcard-импортов, статических
 * сервисов/синглтонов и печати в domain/data, корневой пакет — только ColorPickerApp.
 */
public final class ArchitectureGuard extends TestSuite {
    private static final Pattern PACKAGE_RE = Pattern.compile("(?m)^\\s*package\\s+([\\w.]+)\\s*;");
    private static final Pattern IMPORT_RE = Pattern.compile("(?m)^\\s*import\\s+(static\\s+)?([\\w.*]+)\\s*;");
    private static final Pattern WILDCARD_IMPORT_RE = Pattern.compile("(?m)^\\s*import\\s+(static\\s+)?[\\w.]+\\*\\s*;");
    private static final Pattern PUBLIC_TOP_LEVEL_RE = Pattern.compile(
            "(?m)^public\\s+(?:(?:final|abstract|sealed|non-sealed|strictfp)\\s+)*(?:class|interface|enum|record)\\s+(\\w+)");
    private static final Pattern STATIC_NON_FINAL_FIELD_RE = Pattern.compile(
            "(?m)^\\s*(?:public|private|protected)?\\s*static\\s+(?!final\\b)(?:[\\w.<>?,\\[\\]]+\\s+)+\\w+\\s*(?:=|;)");
    private static final Pattern STATIC_SERVICE_FIELD_RE = Pattern.compile(
            "(?m)^\\s*(?:public|private|protected)?\\s*static\\s+(?:final\\s+)?[\\w.<>?,\\[\\] ]*"
                    + "(?:Service|Repository|Controller|PaletteSource|ColorStateRepository|ColorPickerView)\\s+\\w+\\s*[=;]");
    private static final Pattern GET_INSTANCE_RE = Pattern.compile("\\bgetInstance\\s*\\(");
    private static final Pattern INSTANCE_FIELD_RE = Pattern.compile(
            "(?m)^\\s*(?:public|private|protected)?\\s*static\\s+(?:final\\s+)?\\w+\\s+(?:INSTANCE|instance)\\b\\s*[=;]");

    private final Path sourceRoot;

    public ArchitectureGuard(TestRecorder recorder) {
        super(recorder);
        this.sourceRoot = Path.of(System.getProperty("user.dir"), "src", "ru", "macstudio", "colorpicker");
    }

    public void run() {
        test("architecture guard: layer imports respect domain/data/presentation boundaries", this::checkLayerImports);
        test("architecture guard: one public top-level class per file, name matches file", this::checkSinglePublicClass);
        test("architecture guard: no wildcard imports", this::checkWildcardImports);
        test("architecture guard: no static services/singletons or mutable static state", this::checkStaticServices);
        test("architecture guard: no System.out/err text in domain/data/presentation (including comments)",
                this::checkNoConsoleOutput);
        test("architecture guard: root package contains only ColorPickerApp", this::checkRootPackage);
    }

    /** Полный список нарушений (для отчёта и диагностики). */
    public static List<String> violations(Path sourceRoot) {
        ArchitectureGuard guard = new ArchitectureGuard(new TestRecorder());
        List<String> all = new ArrayList<>();
        guard.collectLayerImportViolations(sourceRoot, all);
        guard.collectSingleClassViolations(sourceRoot, all);
        guard.collectWildcardViolations(sourceRoot, all);
        guard.collectStaticViolations(sourceRoot, all);
        guard.collectConsoleViolations(sourceRoot, all);
        guard.collectRootPackageViolations(sourceRoot, all);
        return all;
    }

    private void checkLayerImports() {
        List<String> v = new ArrayList<>();
        collectLayerImportViolations(sourceRoot, v);
        check(v.isEmpty(), "layer import violations:\n" + String.join("\n", v));
    }

    private void checkSinglePublicClass() {
        List<String> v = new ArrayList<>();
        collectSingleClassViolations(sourceRoot, v);
        check(v.isEmpty(), "class structure violations:\n" + String.join("\n", v));
    }

    private void checkWildcardImports() {
        List<String> v = new ArrayList<>();
        collectWildcardViolations(sourceRoot, v);
        check(v.isEmpty(), "wildcard import violations:\n" + String.join("\n", v));
    }

    private void checkStaticServices() {
        List<String> v = new ArrayList<>();
        collectStaticViolations(sourceRoot, v);
        check(v.isEmpty(), "static service/singleton violations:\n" + String.join("\n", v));
    }

    private void checkNoConsoleOutput() {
        List<String> v = new ArrayList<>();
        collectConsoleViolations(sourceRoot, v);
        check(v.isEmpty(), "console output violations:\n" + String.join("\n", v));
        Path fixture = null;
        try {
            fixture = Files.createTempDirectory("cp-guard-console-");
            Path dir = fixture.resolve("presentation");
            Files.createDirectories(dir);
            Path file = dir.resolve("CommentOnly.java");
            Files.writeString(file, "package x;\n// System.out и System.err в комментарии\npublic class CommentOnly {\n}\n",
                    StandardCharsets.UTF_8);
            List<String> fixtureViolations = new ArrayList<>();
            collectConsoleViolations(fixture, fixtureViolations);
            check(!fixtureViolations.isEmpty(),
                    "presentation comment text System.out/err must be detected: " + fixtureViolations);
        } catch (IOException ex) {
            check(false, "cannot create guard console fixture: " + ex.getMessage());
        } finally {
            if (fixture != null) {
                try {
                    Path dir = fixture.resolve("presentation");
                    Files.deleteIfExists(dir.resolve("CommentOnly.java"));
                    Files.deleteIfExists(dir);
                    Files.deleteIfExists(fixture);
                } catch (IOException ignored) {
                }
            }
        }
    }

    private void checkRootPackage() {
        List<String> v = new ArrayList<>();
        collectRootPackageViolations(sourceRoot, v);
        check(v.isEmpty(), "root package violations:\n" + String.join("\n", v));
    }

    // ------------------------------------------------------------- collectors

    private static void collectLayerImportViolations(Path root, List<String> v) {
        for (Path file : javaFiles(root)) {
            String rel = rel(root, file);
            String layer = layerOf(rel);
            if (layer.equals("testing") || layer.equals("root") || layer.equals("app")) {
                continue;
            }
            List<String> imports = imports(read(file));
            for (String imp : imports) {
                if (layer.equals("domain")) {
                    if (startsWithAny(imp, "javax.swing.", "java.awt.", "com.formdev.", "java.io.", "java.nio.file.",
                            "ru.macstudio.colorpicker.data.", "ru.macstudio.colorpicker.presentation.")) {
                        v.add(rel + ": domain must not import " + imp);
                    }
                } else if (layer.equals("data")) {
                    if (startsWithAny(imp, "ru.macstudio.colorpicker.presentation.", "javax.swing.", "java.awt.",
                            "com.formdev.")) {
                        v.add(rel + ": data must not import " + imp);
                    }
                } else if (layer.equals("presentation")) {
                    if (startsWithAny(imp, "ru.macstudio.colorpicker.data.", "java.io.", "java.nio.file.")) {
                        v.add(rel + ": presentation must not import " + imp);
                    }
                }
            }
        }
    }

    private static void collectSingleClassViolations(Path root, List<String> v) {
        for (Path file : javaFiles(root)) {
            String rel = rel(root, file);
            String text = read(file);
            String fileName = file.getFileName().toString();
            String base = fileName.substring(0, fileName.length() - 5);
            String pkg = packageOf(text);
            String expectedPkg = packageFromRel(rel);
            if (pkg != null && !pkg.equals(expectedPkg)) {
                v.add(rel + ": package " + pkg + " does not match path (" + expectedPkg + ")");
            }
            if (base.equals("package-info")) {
                continue;
            }
            Matcher m = PUBLIC_TOP_LEVEL_RE.matcher(text);
            List<String> names = new ArrayList<>();
            while (m.find()) {
                names.add(m.group(1));
            }
            if (names.size() != 1) {
                v.add(rel + ": expected exactly 1 public top-level class, found " + names);
            } else if (!names.get(0).equals(base)) {
                v.add(rel + ": public class " + names.get(0) + " does not match file name");
            }
        }
    }

    private static void collectWildcardViolations(Path root, List<String> v) {
        for (Path file : javaFiles(root)) {
            String text = read(file);
            Matcher m = WILDCARD_IMPORT_RE.matcher(text);
            while (m.find()) {
                v.add(rel(root, file) + ": wildcard import " + m.group().trim());
            }
        }
    }

    private static void collectStaticViolations(Path root, List<String> v) {
        for (Path file : javaFiles(root)) {
            String rel = rel(root, file);
            String layer = layerOf(rel);
            if (layer.equals("testing")) {
                continue;
            }
            String text = read(file);
            if (GET_INSTANCE_RE.matcher(text).find()) {
                v.add(rel + ": singleton getInstance() is forbidden");
            }
            Matcher inst = INSTANCE_FIELD_RE.matcher(text);
            while (inst.find()) {
                v.add(rel + ": singleton INSTANCE field: " + inst.group().trim());
            }
            Matcher svc = STATIC_SERVICE_FIELD_RE.matcher(text);
            while (svc.find()) {
                v.add(rel + ": static service field: " + svc.group().trim());
            }
            Matcher mut = STATIC_NON_FINAL_FIELD_RE.matcher(text);
            while (mut.find()) {
                v.add(rel + ": mutable static field: " + mut.group().trim());
            }
        }
    }

    private static void collectConsoleViolations(Path root, List<String> v) {
        for (Path file : javaFiles(root)) {
            String rel = rel(root, file);
            String layer = layerOf(rel);
            if (!layer.equals("domain") && !layer.equals("data") && !layer.equals("presentation")) {
                continue;
            }
            String text = read(file);
            if (text.contains("System.out") || text.contains("System.err")) {
                v.add(rel + ": System.out/err text in " + layer + " layer");
            }
        }
    }

    private static void collectRootPackageViolations(Path root, List<String> v) {
        if (!Files.isDirectory(root)) {
            v.add("source root not found: " + root);
            return;
        }
        try (Stream<Path> s = Files.list(root)) {
            List<String> files = s.filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .sorted()
                    .toList();
            for (String f : files) {
                if (f.endsWith(".java") && !f.equals("ColorPickerApp.java")) {
                    v.add("root package must contain only ColorPickerApp.java, found " + f);
                }
            }
        } catch (IOException ex) {
            v.add("cannot list root: " + ex.getMessage());
        }
    }

    // ------------------------------------------------------------- utils

    private static List<Path> javaFiles(Path root) {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> s = Files.walk(root)) {
            return s.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        } catch (IOException ex) {
            return List.of();
        }
    }

    private static String rel(Path root, Path file) {
        return root.relativize(file).toString().replace('\\', '/');
    }

    private static String layerOf(String rel) {
        int slash = rel.indexOf('/');
        if (slash < 0) {
            return "root";
        }
        return rel.substring(0, slash);
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            return "";
        }
    }

    private static String packageOf(String text) {
        Matcher m = PACKAGE_RE.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    private static String packageFromRel(String rel) {
        int slash = rel.lastIndexOf('/');
        String dir = slash < 0 ? "" : rel.substring(0, slash).replace('/', '.');
        return "ru.macstudio.colorpicker" + (dir.isEmpty() ? "" : "." + dir);
    }

    private static List<String> imports(String text) {
        List<String> res = new ArrayList<>();
        Matcher m = IMPORT_RE.matcher(text);
        while (m.find()) {
            res.add(m.group(2));
        }
        return res;
    }

    private static boolean startsWithAny(String value, String... prefixes) {
        for (String p : prefixes) {
            if (value.startsWith(p)) {
                return true;
            }
        }
        return false;
    }
}
