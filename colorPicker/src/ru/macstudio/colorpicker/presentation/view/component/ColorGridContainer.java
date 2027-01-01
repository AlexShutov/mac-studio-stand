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
    private double gridScale = 1.0;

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

    /** Масштаб грида для деградации (1.0 — полные слоты 64×44 и шаги; меньше — пропорционально меньше). */
    public final double gridScale() {
        return gridScale;
    }

    /** Устанавливает масштаб слотов/шагов сетки (кламп 0.5..1.0); пересчитывает размеры. */
    public void setGridScale(double scale) {
        double clamped = Math.max(0.5, Math.min(1.0, scale));
        if (Math.abs(clamped - gridScale) < 1e-9) {
            return;
        }
        gridScale = clamped;
        revalidateHeight();
        revalidate();
        repaint();
    }

    /** Пропорциональный масштаб базового размера сетки (минимум 1 px). */
    protected final int scaled(int base) {
        return Math.max(1, (int) Math.round(base * gridScale));
    }

    /** Ширина одного слота сетки (хук шаблона; база 64 px, масштабируется гридом). */
    protected int slotWidth() {
        return scaled(ColorSlot.SMALL_W);
    }

    /** Высота одного слота сетки (хук шаблона; база 44 px, масштабируется гридом). */
    protected int slotHeight() {
        return scaled(ColorSlot.SMALL_H);
    }

    protected int hgap() {
        return scaled(HGAP);
    }

    protected int vgap() {
        return scaled(VGAP);
    }

    /** Публичные размеры текущих слотов/шагов для компоновки композита. */
    public final int slotWidthPx() {
        return slotWidth();
    }

    public final int slotHeightPx() {
        return slotHeight();
    }

    public final int hgapPx() {
        return hgap();
    }

    public final int vgapPx() {
        return vgap();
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
