package ru.macstudio.colorpicker.presentation.view.component;

import javax.swing.JPanel;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.List;

public final class SwatchWrapPanel extends JPanel {

    /** Размеры маленького свотча списка выбранных цветов. */
    public static final int SWATCH_W = 64;
    public static final int SWATCH_H = 44;
    /** Основной свотч слева ровно в 1.5 раза больше каждого из списка (64×44 -> 96×66). */
    public static final int BIG_W = SWATCH_W * 3 / 2;
    public static final int BIG_H = SWATCH_H * 3 / 2;
    /** Горизонтальный и вертикальный шаг сетки маленьких свотчей (px). */
    public static final int SWATCH_HGAP = 8;
    public static final int SWATCH_VGAP = 10;

    /** Логические пиксели Swing при 96 dpi: 1 см = 96 / 2.54 ≈ 37.795 px. */
    public static int cmToPx(double cm) {
        return (int) Math.round(cm * 96.0 / 2.54);
    }

    /** Отступ от основного свотча до сетки маленьких: 0.5 см = 5 мм ≈ 19 px при 96 dpi. */
    public static final int MAIN_TO_LIST_GAP = cmToPx(0.5);

    private Component big;
    private final List<Component> small = new ArrayList<>();
    private int lastHeight = -1;

    public SwatchWrapPanel() {
        super(new SwatchWrapLayout());
        setOpaque(false);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                revalidateHeight();
            }
        });
    }

    public void setBig(Component component) {
        if (big == component) {
            return;
        }
        if (big != null) {
            remove(big);
        }
        big = component;
        if (component != null) {
            add(component);
        }
        revalidate();
        revalidateHeight();
    }

    public void setSmall(List<? extends Component> components) {
        for (Component c : small) {
            remove(c);
        }
        small.clear();
        if (components != null) {
            for (Component c : components) {
                small.add(c);
                add(c);
            }
        }
        revalidate();
        revalidateHeight();
    }

    public Component getBig() {
        return big;
    }

    public List<Component> getSmall() {
        return small;
    }

    /** Число колонок сетки маленьких свотчей при данной ширине панели (0 — маленьких нет). */
    public int columnsForWidth(int width) {
        if (small.isEmpty()) {
            return 0;
        }
        Insets in = getInsets();
        int available = width - in.left - in.right - BIG_W - MAIN_TO_LIST_GAP;
        return Math.max(1, (available + SWATCH_HGAP) / (SWATCH_W + SWATCH_HGAP));
    }

    /** Высота содержимого (без insets): максимум из большого свотча и сетки строк. */
    public int contentHeightForWidth(int width) {
        int cols = columnsForWidth(width);
        if (cols <= 0) {
            return BIG_H;
        }
        int rows = (small.size() + cols - 1) / cols;
        int gridH = rows * SWATCH_H + (rows - 1) * SWATCH_VGAP;
        return Math.max(BIG_H, gridH);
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
        return BIG_W + MAIN_TO_LIST_GAP + SWATCH_W;
    }

    @Override
    public Dimension getPreferredSize() {
        Insets in = getInsets();
        int width = widthForPreference();
        int prefW = in.left + in.right + BIG_W + (small.isEmpty() ? 0 : MAIN_TO_LIST_GAP + SWATCH_W);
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

    private static final class SwatchWrapLayout implements LayoutManager {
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
            if (!(target instanceof SwatchWrapPanel panel)) {
                return;
            }
            Insets in = panel.getInsets();
            int width = panel.getWidth();
            int top = in.top;
            if (panel.big != null) {
                panel.big.setBounds(in.left, top, BIG_W, BIG_H);
            }
            int count = panel.small.size();
            if (count == 0) {
                return;
            }
            int cols = panel.columnsForWidth(width);
            int gridX = in.left + BIG_W + MAIN_TO_LIST_GAP;
            for (int i = 0; i < count; i++) {
                int col = i % cols;
                int row = i / cols;
                int x = gridX + col * (SWATCH_W + SWATCH_HGAP);
                int y = top + row * (SWATCH_H + SWATCH_VGAP);
                panel.small.get(i).setBounds(x, y, SWATCH_W, SWATCH_H);
            }
        }
    }
}
