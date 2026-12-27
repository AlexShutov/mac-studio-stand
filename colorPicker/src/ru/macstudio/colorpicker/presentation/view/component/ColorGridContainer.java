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
 * Общий переиспользуемый грид-контейнер вьюшек {@link ColorSlot} (Composite):
 * хранит слоты 64×44, раскладывает их wrap-grid сеткой с шагами 8/10 px, имеет высоту
 * по содержимому (wrap_content) и пересчитывает её при resize. Каркас раскладки —
 * Template Method; число колонок задаёт стратегия {@link ColumnStrategy} (Strategy):
 * {@link WidthColumnsStrategy} для второстепенного списка и {@link FixedColumnsStrategy}
 * для контейнера основных ролей. Наследники только наполняют слоты и задают ширину
 * предпочтения.
 */
public abstract class ColorGridContainer extends JPanel {

    /** Горизонтальный и вертикальный шаг сетки слотов (px). */
    public static final int HGAP = 8;
    public static final int VGAP = 10;

    protected final List<ColorSlot> slots = new ArrayList<>();
    private ColumnStrategy columnStrategy;
    private int lastHeight = -1;

    protected ColorGridContainer(ColumnStrategy strategy) {
        super(new GridLayoutManager());
        setOpaque(false);
        setColumnStrategy(strategy);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                revalidateHeight();
            }
        });
    }

    protected final void setColumnStrategy(ColumnStrategy strategy) {
        if (strategy == null) {
            throw new IllegalArgumentException("Стратегия колонок не задана");
        }
        this.columnStrategy = strategy;
    }

    public final ColumnStrategy columnStrategy() {
        return columnStrategy;
    }

    /** Ширина одного слота сетки (хук шаблона; по умолчанию 64 px). */
    protected int slotWidth() {
        return ColorSlot.SMALL_W;
    }

    /** Высота одного слота сетки (хук шаблона; по умолчанию 44 px). */
    protected int slotHeight() {
        return ColorSlot.SMALL_H;
    }

    protected int hgap() {
        return HGAP;
    }

    protected int vgap() {
        return VGAP;
    }

    /** Ширина содержимого в одну колонку/строку для preferred size (хук наследника). */
    protected abstract int preferredWidthHint();

    /** Ширина для расчёта высоты, когда контейнер ещё не разложен. */
    protected int fallbackPreferenceWidth() {
        return preferredWidthHint();
    }

    /** Число колонок сетки при данной ширине (шаблон вызывает стратегию). */
    public final int columnsForWidth(int width) {
        Insets in = getInsets();
        int available = Math.max(0, width - in.left - in.right);
        return Math.max(1, columnStrategy.columnsFor(available, slotWidth(), hgap()));
    }

    /** Высота содержимого (без insets) по числу строк сетки. */
    public final int contentHeightForWidth(int width) {
        if (slots.isEmpty()) {
            return 0;
        }
        int cols = columnsForWidth(width);
        int rows = (slots.size() + cols - 1) / cols;
        return rows * slotHeight() + (rows - 1) * vgap();
    }

    /** Заменяет набор вьюшек-слотов контейнера (Composite: дети = слоты). */
    protected final void replaceSlots(List<ColorSlot> newSlots) {
        removeAll();
        slots.clear();
        if (newSlots != null) {
            for (ColorSlot slot : newSlots) {
                if (slot != null) {
                    slots.add(slot);
                    add(slot);
                }
            }
        }
        revalidate();
        revalidateHeight();
    }

    public List<ColorSlot> getSlots() {
        return List.copyOf(slots);
    }

    protected int widthForPreference() {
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
        return fallbackPreferenceWidth();
    }

    @Override
    public Dimension getPreferredSize() {
        Insets in = getInsets();
        int width = widthForPreference();
        int prefW = in.left + in.right + preferredWidthHint();
        int prefH = in.top + in.bottom + contentHeightForWidth(width);
        return new Dimension(prefW, prefH);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    protected final void revalidateHeight() {
        int h = contentHeightForWidth(getWidth() > 0 ? getWidth() : widthForPreference());
        if (h != lastHeight) {
            lastHeight = h;
            revalidate();
            repaint();
        }
    }

    /**
     * Общий LayoutManager wrap-grid сетки (Template Method): колонки из стратегии,
     * слоты фиксированного размера slotWidth×slotHeight с шагами hgap/vgap.
     */
    private static final class GridLayoutManager implements LayoutManager {
        @Override
        public void addLayoutComponent(String name, Component comp) {
        }

        @Override
        public void removeLayoutComponent(Component comp) {
        }

        @Override
        public Dimension preferredLayoutSize(Container target) {
            return target instanceof ColorGridContainer grid ? grid.getPreferredSize() : new Dimension(0, 0);
        }

        @Override
        public Dimension minimumLayoutSize(Container target) {
            return target instanceof ColorGridContainer grid ? grid.getMinimumSize() : new Dimension(0, 0);
        }

        @Override
        public void layoutContainer(Container target) {
            if (!(target instanceof ColorGridContainer grid)) {
                return;
            }
            Insets in = grid.getInsets();
            int width = grid.getWidth();
            int count = grid.slots.size();
            if (count == 0) {
                return;
            }
            int cols = grid.columnsForWidth(width);
            int sw = grid.slotWidth();
            int sh = grid.slotHeight();
            int hg = grid.hgap();
            int vg = grid.vgap();
            for (int i = 0; i < count; i++) {
                int col = i % cols;
                int row = i / cols;
                int x = in.left + col * (sw + hg);
                int y = in.top + row * (sh + vg);
                grid.slots.get(i).setBounds(x, y, sw, sh);
            }
        }
    }
}
