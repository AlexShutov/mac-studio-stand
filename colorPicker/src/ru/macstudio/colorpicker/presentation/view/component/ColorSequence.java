package ru.macstudio.colorpicker.presentation.view.component;

import java.util.ArrayList;
import java.util.List;

/**
 * Контейнер вьюшек второстепенных цветов ({@link ColorSlot}) на общем грид-контейнере
 * {@link ColorGridContainer}: колонки определяются доступной шириной
 * ({@link WidthColumnsStrategy}), высота — по строкам (wrap_content). Собственные шаги
 * сетки последовательности компактнее общих: 4/6 px (у основных ролей остаются 8/10).
 * Пустой слот добавляется последним элементом последовательности и служит добавлению
 * нового цвета.
 */
public final class ColorSequence extends ColorGridContainer {

    /** Шаги сетки последовательности (px): компактнее общих шагов основных ролей 8/10. */
    public static final int HGAP = 4;
    public static final int VGAP = 6;

    /** Логические пиксели Swing при 96 dpi: 1 см = 96 / 2.54 ≈ 37.795 px. */
    public static int cmToPx(double cm) {
        return (int) Math.round(cm * 96.0 / 2.54);
    }

    /** Отступ от контейнера основных ролей до последовательности: 0.5 см ≈ 19 px. */
    public static final int MAIN_TO_LIST_GAP = cmToPx(0.5);

    public ColorSequence() {
        super(new WidthColumnsStrategy());
    }

    /**
     * Заполняет контейнер вьюшками: второстепенные слоты в порядке списка и пустой слот
     * строго последним элементом.
     */
    public void setSlots(List<ColorSlot> secondary, ColorSlot emptySlot) {
        if (emptySlot == null || !emptySlot.isEmpty()) {
            throw new IllegalArgumentException("Последний слот последовательности должен быть пустым");
        }
        List<ColorSlot> all = new ArrayList<>();
        if (secondary != null) {
            for (ColorSlot slot : secondary) {
                if (slot == null || slot.isEmpty()) {
                    throw new IllegalArgumentException("Второстепенный слот должен быть цветным");
                }
                all.add(slot);
            }
        }
        all.add(emptySlot);
        replaceSlots(all);
    }

    /** Второстепенные слоты без последнего пустого. */
    public List<ColorSlot> getSecondarySlots() {
        List<ColorSlot> all = getSlots();
        return List.copyOf(all.subList(0, Math.max(0, all.size() - 1)));
    }

    /** Пустой слот добавления — всегда последний. */
    public ColorSlot getEmptySlot() {
        List<ColorSlot> all = getSlots();
        return all.isEmpty() ? null : all.get(all.size() - 1);
    }

    @Override
    protected int hgap() {
        return scaled(HGAP);
    }

    @Override
    protected int vgap() {
        return scaled(VGAP);
    }

    @Override
    protected int preferredWidthHint() {
        return scaled(ColorSlot.SMALL_W);
    }

    @Override
    protected int fallbackPreferenceWidth() {
        return 3 * scaled(ColorSlot.SMALL_W) + 2 * scaled(HGAP);
    }
}
