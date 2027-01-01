package ru.macstudio.colorpicker.domain.port;

import java.util.Optional;
import java.util.OptionalInt;

import ru.macstudio.colorpicker.domain.model.DockState;
import ru.macstudio.colorpicker.domain.model.WindowBounds;

/** Запоминание состояния пристыковки панели визуализации между запусками. */
public interface DockStateRepository {
    Optional<DockState> load();

    void save(DockState state);

    /** Идентификатор экрана (GraphicsDevice.getIDstring()), на котором открывалось главное окно. */
    default Optional<String> loadScreenId() {
        return Optional.empty();
    }

    default void saveScreenId(String screenId) {
    }

    /**
     * Границы главного окна в системном Preferences (macOS plist / Windows реестр).
     * Пусто, если границы ещё не сохранялись или хранилище недоступно.
     */
    default Optional<WindowBounds> loadWindowBounds() {
        return Optional.empty();
    }

    /** Сохранить границы главного окна в системном Preferences (macOS plist / Windows реестр). */
    default void saveWindowBounds(WindowBounds bounds) {
    }

    /** Ширина левой ячейки (позиция перегородки между 3D и таблицами) в пристыкованном окне. */
    default OptionalInt loadDividerLeftCellWidth() {
        return OptionalInt.empty();
    }

    /** Сохранить позицию перегородки между 3D и таблицами. */
    default void saveDividerLeftCellWidth(int leftCellWidth) {
    }
}
