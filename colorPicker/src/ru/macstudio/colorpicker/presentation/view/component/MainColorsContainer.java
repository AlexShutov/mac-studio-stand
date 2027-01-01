package ru.macstudio.colorpicker.presentation.view.component;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.MainColorRole;

/**
 * Контейнер 5 основных цветов-ролей {@link MainColorRole} на общем грид-контейнере
 * {@link ColorGridContainer} с фиксированными колонками ({@link FixedColumnsStrategy}):
 * в wide-режиме 2 колонки и перенос по вертикали для 5 ролей — 3 ряда (2+2+1),
 * ширина 136 px, высота 152 px; в vertical-режиме 1 колонка × 5 рядов,
 * ширина 64 px, высота 260 px. Слоты того же размера 64×44, что и второстепенные,
 * рисуют глиф роли и кликом выбирают MAIN(role).
 */
public final class MainColorsContainer extends ColorGridContainer {

    /** Ориентация контейнера основных ролей; задаёт число колонок фиксированной стратегии. */
    public enum Orientation {
        WIDE(2),
        VERTICAL(1);

        private final int columns;

        Orientation(int columns) {
            this.columns = columns;
        }

        public int columns() {
            return columns;
        }
    }

    public static final int ROLE_COUNT = MainColorRole.COUNT;
    public static final int WIDE_COLUMNS = Orientation.WIDE.columns();
    public static final int VERTICAL_COLUMNS = Orientation.VERTICAL.columns();
    public static final int WIDE_ROWS = (ROLE_COUNT + WIDE_COLUMNS - 1) / WIDE_COLUMNS;
    public static final int VERTICAL_ROWS = ROLE_COUNT;
    public static final int WIDE_WIDTH = WIDE_COLUMNS * ColorSlot.SMALL_W + (WIDE_COLUMNS - 1) * HGAP;
    public static final int WIDE_HEIGHT = WIDE_ROWS * ColorSlot.SMALL_H + (WIDE_ROWS - 1) * VGAP;
    public static final int VERTICAL_WIDTH = ColorSlot.SMALL_W;
    public static final int VERTICAL_HEIGHT = VERTICAL_ROWS * ColorSlot.SMALL_H + (VERTICAL_ROWS - 1) * VGAP;

    private final EnumMap<MainColorRole, ColorSlot> roleSlots = new EnumMap<>(MainColorRole.class);
    private Orientation orientation = Orientation.WIDE;

    public MainColorsContainer(Map<MainColorRole, AppColor> initialColors, Consumer<MainColorRole> onRoleClicked) {
        super(new FixedColumnsStrategy(WIDE_COLUMNS));
        List<ColorSlot> ordered = new ArrayList<>(ROLE_COUNT);
        for (MainColorRole role : MainColorRole.values()) {
            AppColor color = initialColors == null ? null : initialColors.get(role);
            if (color == null) {
                throw new IllegalArgumentException("Не задан цвет роли " + role.code());
            }
            ColorSlot slot = ColorSlot.main(role, color, () -> {
                if (onRoleClicked != null) {
                    onRoleClicked.accept(role);
                }
            });
            roleSlots.put(role, slot);
            ordered.add(slot);
        }
        replaceSlots(ordered);
    }

    public Orientation getOrientation() {
        return orientation;
    }

    /** Переключает ориентацию (wide 2 колонки / vertical 1 колонка) через стратегию колонок. */
    public void setOrientation(Orientation orientation) {
        if (orientation == null) {
            throw new IllegalArgumentException("Ориентация не задана");
        }
        if (this.orientation == orientation) {
            return;
        }
        this.orientation = orientation;
        setColumnStrategy(new FixedColumnsStrategy(orientation.columns()));
        revalidate();
        revalidateHeight();
        repaint();
    }

    public ColorSlot slotFor(MainColorRole role) {
        return roleSlots.get(role);
    }

    /** Обновляет цвета ролей и ICE-выделение единственной выбранной роли (selectedRole может быть null). */
    public void show(Map<MainColorRole, AppColor> colors, MainColorRole selectedRole) {
        for (MainColorRole role : MainColorRole.values()) {
            ColorSlot slot = roleSlots.get(role);
            AppColor color = colors == null ? null : colors.get(role);
            if (color != null) {
                slot.setColor(color);
            }
            slot.setSelected(selectedRole != null && role == selectedRole);
        }
        repaint();
    }

    /** Ширина wide-ориентации при текущем масштабе грида. */
    public int wideWidth() {
        return WIDE_COLUMNS * slotWidthPx() + (WIDE_COLUMNS - 1) * hgapPx();
    }

    /** Высота wide-ориентации при текущем масштабе грида. */
    public int wideHeight() {
        return WIDE_ROWS * slotHeightPx() + (WIDE_ROWS - 1) * vgapPx();
    }

    /** Ширина vertical-ориентации при текущем масштабе грида. */
    public int verticalWidth() {
        return slotWidthPx();
    }

    /** Высота vertical-ориентации при текущем масштабе грида. */
    public int verticalHeight() {
        return VERTICAL_ROWS * slotHeightPx() + (VERTICAL_ROWS - 1) * vgapPx();
    }

    @Override
    protected int preferredWidthHint() {
        return orientation == Orientation.WIDE ? wideWidth() : verticalWidth();
    }
}
