package ru.macstudio.colorpicker.testing;

/** Базовый класс слоистых наборов проверок: доступ к сборщику и общим утверждениям. */
public abstract class TestSuite {
    protected final TestRecorder recorder;

    protected TestSuite(TestRecorder recorder) {
        this.recorder = recorder;
    }

    protected void test(String name, TestRecorder.ThrowingRunnable body) {
        recorder.test(name, body);
    }

    protected static void check(boolean condition, String message) {
        TestRecorder.check(condition, message);
    }

    protected static void eq(Object expected, Object actual, String message) {
        TestRecorder.eq(expected, actual, message);
    }
}
