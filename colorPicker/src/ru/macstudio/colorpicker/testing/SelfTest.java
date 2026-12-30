package ru.macstudio.colorpicker.testing;

/**
 * Агрегатор самопроверок без GUI (java -jar color-picker.jar --test).
 * Выводит [OK]/[FAIL] по каждой проверке и SELF-TEST RESULT: PASS (N/N tests) / FAIL,
 * код возврата 0/1. Слоистые наборы: DomainSelfTest, DataSelfTest, PresentationSelfTest,
 * ArchitectureGuard. Тесты не трогают реальный colors.json.
 */
public final class SelfTest {

    private SelfTest() {
    }

    public static int run() {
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
