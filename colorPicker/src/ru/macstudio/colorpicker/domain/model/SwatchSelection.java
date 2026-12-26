package ru.macstudio.colorpicker.domain.model;

/**
 * Взаимоисключающее выделение свотчей: основной (большой), один из списка выбранных цветов,
 * новый цвет в последнем пустом слоте (NEW, pending) или ничего. По умолчанию выделения нет;
 * действия со списком не создают его самовольно.
 */
public final class SwatchSelection {
    public enum Kind { NONE, MAIN, SMALL, NEW }

    private Kind kind = Kind.NONE;
    private int smallIndex = -1;

    public Kind kind() {
        return kind;
    }

    public boolean isMainSelected() {
        return kind == Kind.MAIN;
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
        smallIndex = -1;
    }

    public void selectMain() {
        kind = Kind.MAIN;
        smallIndex = -1;
    }

    public void selectSmall(int index) {
        if (index < 0) {
            clear();
            return;
        }
        kind = Kind.SMALL;
        smallIndex = index;
    }

    /** Выбирает последний пустой слот как pending-новый цвет. */
    public void selectNew() {
        kind = Kind.NEW;
        smallIndex = -1;
    }

    /** Клик по палитре проекта сбрасывает выделение в «нет выделения». */
    public void onPaletteClick() {
        clear();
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
