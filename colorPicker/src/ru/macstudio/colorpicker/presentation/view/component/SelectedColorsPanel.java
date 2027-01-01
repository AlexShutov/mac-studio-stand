package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

import javax.swing.JPanel;

/**
 * Композит верхнего уровня внутри карточки выбранных цветов: слева контейнер основных
 * цветов-ролей {@link MainColorsContainer}, справа через зазор 19 px — последовательность
 * второстепенных слотов {@link ColorSequence}. Раскладку и выбор ориентации выполняет
 * {@link AdaptiveColorsLayout} по стратегии {@link ColorsOrientationStrategy}; высота тела
 * wrap_content равна max(высота основных, высота строк вторичных), список переносится
 * вниз при сужении ширины, а основные переключаются wide↔vertical по порогу ёмкости строки.
 */
public final class SelectedColorsPanel extends JPanel {

    public static final int MAIN_TO_LIST_GAP = ColorSequence.MAIN_TO_LIST_GAP;
    public static final int PREFERRED_WIDTH = MainColorsContainer.WIDE_WIDTH + MAIN_TO_LIST_GAP + ColorSlot.SMALL_W;

    private final MainColorsContainer mainColors;
    private final ColorSequence sequence;
    private final ColorsOrientationStrategy orientationStrategy;
    private int lastHeight = -1;
    private double gridScale = 1.0;

    public SelectedColorsPanel(MainColorsContainer mainColors, ColorSequence sequence,
                               ColorsOrientationStrategy orientationStrategy) {
        super(new AdaptiveColorsLayout(orientationStrategy));
        if (mainColors == null) {
            throw new IllegalArgumentException("Контейнер основных цветов не задан");
        }
        if (sequence == null) {
            throw new IllegalArgumentException("Последовательность вторичных слотов не задана");
        }
        if (orientationStrategy == null) {
            throw new IllegalArgumentException("Стратегия ориентации не задана");
        }
        this.mainColors = mainColors;
        this.sequence = sequence;
        this.orientationStrategy = orientationStrategy;
        setOpaque(false);
        add(mainColors);
        add(sequence);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                refreshLayout();
            }
        });
    }

    public MainColorsContainer mainColors() {
        return mainColors;
    }

    public ColorSequence sequence() {
        return sequence;
    }

    public ColorsOrientationStrategy orientationStrategy() {
        return orientationStrategy;
    }

    /** Текущий масштаб грида слотов (1.0 — полные 64×44 и шаги). */
    public double gridScale() {
        return gridScale;
    }

    /** Устанавливает масштаб грида обоих контейнеров и пересчитывает ориентацию/высоту. */
    public void setGridScale(double scale) {
        double clamped = Math.max(0.5, Math.min(1.0, scale));
        if (Math.abs(clamped - gridScale) < 1e-9) {
            return;
        }
        gridScale = clamped;
        mainColors.setGridScale(clamped);
        sequence.setGridScale(clamped);
        refreshLayout();
        revalidate();
        repaint();
    }

    /** Ориентация основных цветов, которую стратегия выберет при данной ширине контента и текущем масштабе. */
    public MainColorsContainer.Orientation orientationForWidth(int contentWidth) {
        return orientationStrategy.choose(contentWidth, sequence.getSlots().size(), gridScale);
    }

    /** Высота тела (без insets) при данной ширине контента: max(основные, строки вторичных). */
    public int contentHeightForWidth(int contentWidth) {
        return contentHeightForScale(contentWidth, gridScale);
    }

    /** Высота тела при заданном масштабе грида без изменения текущего состояния вьюх. */
    public int contentHeightForScale(int contentWidth, double scale) {
        double clamped = Math.max(0.5, Math.min(1.0, scale));
        MainColorsContainer.Orientation orientation = orientationStrategy.choose(
                contentWidth, sequence.getSlots().size(), clamped);
        int mainW = orientation == MainColorsContainer.Orientation.WIDE
                ? CapacityOrientationStrategy.wideMainWidth(clamped)
                : CapacityOrientationStrategy.verticalMainWidth(clamped);
        int mainH = orientation == MainColorsContainer.Orientation.WIDE
                ? CapacityOrientationStrategy.wideMainHeight(clamped)
                : CapacityOrientationStrategy.verticalMainHeight(clamped);
        int slotW = CapacityOrientationStrategy.scaled(ColorSlot.SMALL_W, clamped);
        int slotH = CapacityOrientationStrategy.scaled(ColorSlot.SMALL_H, clamped);
        int seqHg = CapacityOrientationStrategy.scaled(ColorSequence.HGAP, clamped);
        int seqVg = CapacityOrientationStrategy.scaled(ColorSequence.VGAP, clamped);
        int gap = CapacityOrientationStrategy.mainToListGap(clamped);
        int seqW = Math.max(slotW, contentWidth - mainW - gap);
        int count = sequence.getSlots().size();
        if (count <= 0) {
            return mainH;
        }
        int step = Math.max(1, slotW + seqHg);
        int cols = Math.max(1, (Math.max(0, seqW) + seqHg) / step);
        int rows = (count + cols - 1) / cols;
        int seqH = rows * slotH + (rows - 1) * seqVg;
        return Math.max(mainH, seqH);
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
        return PREFERRED_WIDTH;
    }

    private int contentWidthForPreference() {
        Insets in = getInsets();
        return Math.max(0, widthForPreference() - in.left - in.right);
    }

    /** Синхронизирует ориентацию основных с текущей шириной и пересчитывает высоту. */
    public void refreshLayout() {
        int contentW = contentWidthForPreference();
        MainColorsContainer.Orientation orientation = orientationForWidth(contentW);
        if (mainColors.getOrientation() != orientation) {
            mainColors.setOrientation(orientation);
        }
        int h = contentHeightForWidth(contentW);
        if (h != lastHeight) {
            lastHeight = h;
            revalidate();
            repaint();
        }
    }

    @Override
    public Dimension getPreferredSize() {
        Insets in = getInsets();
        int width = widthForPreference();
        int contentW = Math.max(0, width - in.left - in.right);
        int prefW = in.left + in.right + PREFERRED_WIDTH;
        int prefH = in.top + in.bottom + contentHeightForWidth(contentW);
        return new Dimension(prefW, prefH);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }
}
