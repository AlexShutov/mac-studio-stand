package ru.macstudio.colorpicker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Состояние выбора: основной цвет и упорядоченный список цветов цикла. */
public final class ColorState {
    private AppColor mainColor;
    private final List<AppColor> selected = new ArrayList<>();

    public ColorState(AppColor mainColor) {
        this.mainColor = mainColor != null ? mainColor : Palette.ALL.get(0);
    }

    public AppColor getMainColor() {
        return mainColor;
    }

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

    /** Добавляет цвет в конец цикла; при точном RGB-дубле возвращает false. */
    public boolean addSelected(AppColor color) {
        if (color == null || indexOfRgb(color.r, color.g, color.b) >= 0) {
            return false;
        }
        selected.add(color);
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

    public AppColor removeSelected(int index) {
        if (index < 0 || index >= selected.size()) {
            throw new IndexOutOfBoundsException("Нет цвета с позицией " + index);
        }
        return selected.remove(index);
    }

    public boolean moveUp(int index) {
        if (index <= 0 || index >= selected.size()) {
            return false;
        }
        Collections.swap(selected, index, index - 1);
        return true;
    }

    public boolean moveDown(int index) {
        if (index < 0 || index >= selected.size() - 1) {
            return false;
        }
        Collections.swap(selected, index, index + 1);
        return true;
    }

    public void clearSelected() {
        selected.clear();
    }

    /** Заменяет список выбранных цветов, сохраняя порядок и отбрасывая дубли. */
    public void replaceSelected(List<AppColor> colors) {
        selected.clear();
        if (colors != null) {
            for (AppColor c : colors) {
                addSelected(c);
            }
        }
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
}
