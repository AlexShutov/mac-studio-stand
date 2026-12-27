package ru.macstudio.colorpicker.presentation.view;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.StatusMessage;

/**
 * Узкий порт отрисовки: контроллер формирует снимок состояния и статус,
 * окно (Swing) только отображает их. Благодаря этому контроллер тестируется
 * headless через фейковую реализацию этого интерфейса.
 */
public interface ColorPickerView {

    /** Полная перерисовка по неизменяемому снимку состояния. */
    void render(ColorPickerViewModel viewModel);

    /** Обновление статусной строки (без бизнес-логики). */
    void showStatus(StatusMessage status);

    /** Ошибка на границе действия (например, сохранение не удалось). */
    void showError(String title, String message);
}
