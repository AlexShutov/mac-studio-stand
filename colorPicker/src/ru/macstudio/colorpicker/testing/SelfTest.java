package ru.macstudio.colorpicker.testing;

/**
 * Агрегатор самопроверок без GUI (java -jar color-picker.jar --test).
 * Выводит [OK]/[FAIL] по каждой проверке и SELF-TEST RESULT: PASS (N/N tests) / FAIL,
 * код возврата 0/1. Слоистые наборы: DomainSelfTest, DataSelfTest, PresentationSelfTest,
 * ArchitectureGuard. Тесты не трогают реальный colors.json.
 */
public final class SelfTest {
    /** Свойство JDK: отключает нативные пиры AWT/Swing, окна карточек не вспыхивают поверх приложений. */
    public static final String HEADLESS_PROPERTY = "java.awt.headless";
    /** Свойство macOS: процесс без иконки в Dock и без активации в Space (вне macOS игнорируется). */
    public static final String MAC_UI_ELEMENT_PROPERTY = "apple.awt.UIElement";
    private static final String HEADLESS_TRUE = "true";

    private SelfTest() {
    }

    /**
     * Включает настоящий headless до инициализации AWT: вызывается из {@code ColorPickerApp} до создания
     * сервисов и в начале {@link #run()} как защита для прямого запуска SelfTest/через CliRunner.
     */
    public static void enableHeadlessMode() {
        System.setProperty(HEADLESS_PROPERTY, HEADLESS_TRUE);
        System.setProperty(MAC_UI_ELEMENT_PROPERTY, HEADLESS_TRUE);
    }

    public static int run() {
        enableHeadlessMode();
        System.out.println("Color Picker self-test (headless, no GUI)");
        TestRecorder recorder = new TestRecorder();
        new DomainSelfTest(recorder).run();
        new DataSelfTest(recorder).run();
        new PresentationSelfTest(recorder).run();
        new ArchitectureGuard(recorder).run();
        System.out.println();
        if (recorder.allPassed()) {
            System.out.println("SELF-TEST RESULT: PASS (" + recorder.passed() + "/" + recorder.total() + " tests)");
            return 0;
        }
        System.out.println("SELF-TEST RESULT: FAIL (" + recorder.passed() + "/" + recorder.total() + ")");
        for (String f : recorder.failures()) {
            System.out.println("  FAILED: " + f);
        }
        return 1;
    }
}
