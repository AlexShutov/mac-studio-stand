package ru.macstudio.colorpicker.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Агрегат состояния выбора: основной (текущий) цвет, упорядоченный список цветов цикла
 * и взаимоисключающее выделение свотчей ({@link SwatchSelection}: NONE/MAIN/SMALL).
 */
public final class ColorState {
    private AppColor mainColor;
    private final List<AppColor> selected = new ArrayList<>();
    private final SwatchSelection selection = new SwatchSelection();

    public ColorState(AppColor mainColor) {
        if (mainColor == null) {
            throw new IllegalArgumentException("Основной цвет не задан");
        }
        this.mainColor = mainColor;
    }

    public AppColor getMainColor() {
        return mainColor;
    }

    /** Меняет только основной цвет; список выбранных цветов и выделение не меняются. */
    public void setMainColor(AppColor color) {
        if (color != null) {
            this.mainColor = color;
        }
    }

    public List<AppColor> getSelectedColors() {
        return Collections.unmodifiableList(selected);
    }

    public int indexOfRgb(int r, int g, int b) {
        for (int i = 0; i < selected.size(); i++) {
            AppColor c = selected.get(i);
            if (c.r == r && c.g == g && c.b == b) {
                return i;
            }
        }
        return -1;
    }

    /** Добавляет цвет в конец цикла; при точном RGB-дубле возвращает false. Выделение не появляется само. */
    public boolean addSelected(AppColor color) {
        if (color == null || indexOfRgb(color.r, color.g, color.b) >= 0) {
            return false;
        }
        selected.add(color);
        selection.onListSizeChanged(selected.size());
        return true;
    }

    /** Заменяет цвет по индексу (дубли разрешены). Правки основного цвета в пикере список не меняют. */
    public void setSelected(int index, AppColor color) {
        if (index < 0 || index >= selected.size()) {
            throw new IndexOutOfBoundsException("Нет цвета с позицией " + index);
        }
        if (color != null) {
            selected.set(index, color);
        }
    }

    /** Индекс активного свотча при загрузке: совпадающий с main, иначе 0; -1 для пустого списка. */
    public int activeIndexForMain() {
        if (selected.isEmpty()) {
            return -1;
        }
        int idx = indexOfRgb(mainColor.r, mainColor.g, mainColor.b);
        return idx >= 0 ? idx : 0;
    }

    /** Удаляет элемент; выделение удалённого сбрасывается, следующие сдвигаются. */
    public AppColor removeSelected(int index) {
        if (index < 0 || index >= selected.size()) {
            throw new IndexOutOfBoundsException("Нет цвета с позицией " + index);
        }
        AppColor removed = selected.remove(index);
        selection.onRemove(index);
        selection.onListSizeChanged(selected.size());
        return removed;
    }

    /** Меняет местами элемент с предыдущим; выделение следует за тем же элементом. */
    public boolean moveUp(int index) {
        if (index <= 0 || index >= selected.size()) {
            return false;
        }
        Collections.swap(selected, index, index - 1);
        selection.onMove(index, index - 1);
        return true;
    }

    /** Меняет местами элемент со следующим; выделение следует за тем же элементом. */
    public boolean moveDown(int index) {
        if (index < 0 || index >= selected.size() - 1) {
            return false;
        }
        Collections.swap(selected, index, index + 1);
        selection.onMove(index, index + 1);
        return true;
    }

    /** Очищает список; выделение маленького свотча сбрасывается, основное сохраняется. */
    public void clearSelected() {
        selected.clear();
        selection.onClear();
        selection.onListSizeChanged(0);
    }

    /** Заменяет список выбранных цветов, сохраняя порядок и отбрасывая дубли. */
    public void replaceSelected(List<AppColor> colors) {
        selected.clear();
        if (colors != null) {
            for (AppColor c : colors) {
                if (c == null || indexOfRgb(c.r, c.g, c.b) >= 0) {
                    continue;
                }
                selected.add(c);
            }
        }
        selection.onListSizeChanged(selected.size());
    }

    public boolean isFallback() {
        return selected.isEmpty();
    }

    public int cycleLength() {
        return selected.isEmpty() ? 1 : selected.size();
    }

    public List<Assignment.Entry> assignment() {
        return Assignment.assign(selected, mainColor);
    }

    // ------------------------------------------------------------- выделение

    public SwatchSelection.Kind selectionKind() {
        return selection.kind();
    }

    public boolean isMainSelected() {
        return selection.isMainSelected();
    }

    public int smallSelectedIndex() {
        return selection.smallIndex();
    }

    public boolean isSmallSelected(int index) {
        return selection.isSmallSelected(index);
    }

    public void selectMain() {
        selection.selectMain();
    }

    public void selectSmall(int index) {
        selection.selectSmall(index);
    }

    /** Клик по палитре проекта: выделение сбрасывается в «нет выделения». */
    public void onPaletteClick() {
        selection.onPaletteClick();
    }

    public void clearSelection() {
        selection.clear();
    }
}
