package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JPanel;

/**
 * Контейнер вьюшек второстепенных цветов ({@link ColorSlot}): горизонтальный список,
 * который переносится в grid при превышении ширины и имеет высоту по содержимому.
 * Пустой слот добавляется последним элементом последовательности и служит добавлению
 * нового цвета в набор.
 */
public final class ColorSequence extends JPanel {

    /** Горизонтальный и вертикальный шаг сетки второстепенных слотов (px). */
    public static final int HGAP = 8;
    public static final int VGAP = 10;

    /** Логические пиксели Swing при 96 dpi: 1 см = 96 / 2.54 ≈ 37.795 px. */
    public static int cmToPx(double cm) {
        return (int) Math.round(cm * 96.0 / 2.54);
    }

    /** Отступ от основного слота до последовательности второстепенных: 0.5 см ≈ 19 px. */
    public static final int MAIN_TO_LIST_GAP = cmToPx(0.5);

    private final List<ColorSlot> slots = new ArrayList<>();
    private int lastHeight = -1;

    public ColorSequence() {
        super(new SequenceLayout());
        setOpaque(false);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                revalidateHeight();
            }
        });
    }

    /**
     * Заполняет контейнер вьюшками: второстепенные слоты в порядке списка и пустой слот
     * строго последним элементом.
     */
    public void setSlots(List<ColorSlot> secondary, ColorSlot emptySlot) {
        if (emptySlot == null || !emptySlot.isEmpty()) {
            throw new IllegalArgumentException("Последний слот последовательности должен быть пустым");
        }
        removeAll();
        slots.clear();
        if (secondary != null) {
            for (ColorSlot slot : secondary) {
                if (slot == null || slot.isEmpty()) {
                    throw new IllegalArgumentException("Второстепенный слот должен быть цветным");
                }
                slots.add(slot);
                add(slot);
            }
        }
        slots.add(emptySlot);
        add(emptySlot);
        revalidate();
        revalidateHeight();
    }

    public List<ColorSlot> getSlots() {
        return List.copyOf(slots);
    }

    /** Второстепенные слоты без последнего пустого. */
    public List<ColorSlot> getSecondarySlots() {
        return List.copyOf(slots.subList(0, Math.max(0, slots.size() - 1)));
    }

    /** Пустой слот добавления — всегда последний. */
    public ColorSlot getEmptySlot() {
        return slots.isEmpty() ? null : slots.get(slots.size() - 1);
    }

    /** Число колонок сетки слотов при данной ширине контейнера. */
    public int columnsForWidth(int width) {
        Insets in = getInsets();
        int available = width - in.left - in.right;
        int slotW = ColorSlot.SMALL_W;
        return Math.max(1, (available + HGAP) / (slotW + HGAP));
    }

    /** Высота содержимого (без insets) по числу строк сетки. */
    public int contentHeightForWidth(int width) {
        if (slots.isEmpty()) {
            return 0;
        }
        int cols = columnsForWidth(width);
        int rows = (slots.size() + cols - 1) / cols;
        return rows * ColorSlot.SMALL_H + (rows - 1) * VGAP;
    }

    private int widthForPreference() {
        int w = getWidth();
        if (w > 0) {
            return w;
        }
        int subtract = 0;
        Container p = getParent();
        while (p != null) {
            Insets pi = p.getInsets();
            subtract += pi.left + pi.right;
            if (p.getWidth() > 0) {
                int ww = p.getWidth() - subtract;
                if (ww > 0) {
                    return ww;
                }
            }
            p = p.getParent();
        }
        return 3 * ColorSlot.SMALL_W + 2 * HGAP;
    }

    @Override
    public Dimension getPreferredSize() {
        Insets in = getInsets();
        int width = widthForPreference();
        int prefW = in.left + in.right + ColorSlot.SMALL_W;
        int prefH = in.top + in.bottom + contentHeightForWidth(width);
        return new Dimension(prefW, prefH);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    private void revalidateHeight() {
        int h = contentHeightForWidth(getWidth() > 0 ? getWidth() : widthForPreference());
        if (h != lastHeight) {
            lastHeight = h;
            revalidate();
            repaint();
        }
    }

    private static final class SequenceLayout implements LayoutManager {
        @Override
        public void addLayoutComponent(String name, Component comp) {
        }

        @Override
        public void removeLayoutComponent(Component comp) {
        }

        @Override
        public Dimension preferredLayoutSize(Container target) {
            return target.getPreferredSize();
        }

        @Override
        public Dimension minimumLayoutSize(Container target) {
            return target.getMinimumSize();
        }

        @Override
        public void layoutContainer(Container target) {
            if (!(target instanceof ColorSequence sequence)) {
                return;
            }
            Insets in = sequence.getInsets();
            int width = sequence.getWidth();
            int count = sequence.slots.size();
            if (count == 0) {
                return;
            }
            int cols = sequence.columnsForWidth(width);
            for (int i = 0; i < count; i++) {
                int col = i % cols;
                int row = i / cols;
                int x = in.left + col * (ColorSlot.SMALL_W + HGAP);
                int y = in.top + row * (ColorSlot.SMALL_H + VGAP);
                sequence.slots.get(i).setBounds(x, y, ColorSlot.SMALL_W, ColorSlot.SMALL_H);
            }
        }
    }
}
