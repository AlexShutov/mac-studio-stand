package ru.macstudio.colorpicker.domain.model;

/**
 * Взаимоисключающее выделение свотчей: основной слот одной из ролей {@link MainColorRole},
 * один из списка выбранных цветов, новый цвет в последнем пустом слоте (NEW, pending) или
 * ничего. По умолчанию выделения нет; действия со списком не создают его самовольно.
 * Сервис загрузки после старта выделяет активную основную роль (по умолчанию BACKLIGHT).
 */
public final class SwatchSelection {
    public enum Kind { NONE, MAIN, SMALL, NEW }

    private Kind kind = Kind.NONE;
    private MainColorRole mainRole;
    private int smallIndex = -1;

    public Kind kind() {
        return kind;
    }

    public boolean isMainSelected() {
        return kind == Kind.MAIN;
    }

    /** Роль выделенного основного слота; null, если выделен не MAIN. */
    public MainColorRole mainRole() {
        return kind == Kind.MAIN ? mainRole : null;
    }

    public boolean isMainSelected(MainColorRole role) {
        return kind == Kind.MAIN && role != null && mainRole == role;
    }

    /** Выбран последний пустой слот как «новый цвет» (pending, ещё не добавлен в список). */
    public boolean isNewSelected() {
        return kind == Kind.NEW;
    }

    public int smallIndex() {
        return kind == Kind.SMALL ? smallIndex : -1;
    }

    public boolean isSmallSelected(int index) {
        return kind == Kind.SMALL && smallIndex == index;
    }

    public void clear() {
        kind = Kind.NONE;
        mainRole = null;
        smallIndex = -1;
    }

    /** Выбирает основной слот конкретной роли. */
    public void selectMain(MainColorRole role) {
        kind = Kind.MAIN;
        mainRole = role == null ? MainColorRole.DEFAULT : role;
        smallIndex = -1;
    }

    /** Совместимый вход без роли: выбирает роль по умолчанию (нижняя подсветка). */
    public void selectMain() {
        selectMain(MainColorRole.DEFAULT);
    }

    public void selectSmall(int index) {
        if (index < 0) {
            clear();
            return;
        }
        kind = Kind.SMALL;
        mainRole = null;
        smallIndex = index;
    }

    /** Выбирает последний пустой слот как pending-новый цвет. */
    public void selectNew() {
        kind = Kind.NEW;
        mainRole = null;
        smallIndex = -1;
    }

    /** Размер списка изменился (добавление/удаление/очистка): выделение не появляется само. */
    public void onListSizeChanged(int size) {
        if (kind == Kind.SMALL && (smallIndex < 0 || smallIndex >= size)) {
            clear();
        }
    }

    /** Перемещение элемента index на позицию target: выделение следует за тем же элементом. */
    public void onMove(int index, int target) {
        if (kind != Kind.SMALL) {
            return;
        }
        if (smallIndex == index) {
            smallIndex = target;
        } else if (smallIndex == target) {
            smallIndex = index;
        }
    }

    /** Удаление элемента index: удалённый выделенный сбрасывается, следующие сдвигаются. */
    public void onRemove(int index) {
        if (kind != Kind.SMALL) {
            return;
        }
        if (smallIndex == index) {
            clear();
        } else if (smallIndex > index) {
            smallIndex--;
        }
    }

    /** Очистка списка: выделение маленького свотча или pending сбрасывается, основной остаётся выделенным. */
    public void onClear() {
        if (kind == Kind.SMALL || kind == Kind.NEW) {
            clear();
        }
    }
}
