package ru.macstudio.colorpicker.testing;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Сборщик результатов самопроверок в прежнем формате вывода [OK]/[FAIL]. */
public final class TestRecorder {

    @FunctionalInterface
    public interface ThrowingRunnable {
        void run() throws Exception;
    }

    private int tests;
    private int passed;
    private final List<String> failures = new ArrayList<>();

    public void test(String name, ThrowingRunnable body) {
        tests++;
        try {
            body.run();
            passed++;
            System.out.println("[OK]   " + name);
        } catch (Throwable t) {
            String msg = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            failures.add(name + " -> " + msg);
            System.out.println("[FAIL] " + name + " -> " + msg);
        }
    }

    public int total() {
        return tests;
    }

    public int passed() {
        return passed;
    }

    public List<String> failures() {
        return List.copyOf(failures);
    }

    public boolean allPassed() {
        return failures.isEmpty();
    }

    public static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void eq(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + ": expected=" + expected + " actual=" + actual);
        }
    }
}
