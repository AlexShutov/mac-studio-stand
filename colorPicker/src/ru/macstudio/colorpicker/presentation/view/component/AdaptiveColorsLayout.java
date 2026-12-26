package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;

/**
 * LayoutManager координатора {@link SelectedColorsPanel}: слева контейнер основных ролей
 * x=0,y=0, справа через зазор 19 px — вторичная последовательность; высота тела —
 * max(высота основных, высота строк вторичных). Ориентация основных выбирается стратегией
 * {@link ColorsOrientationStrategy} по фактической ширине контента и числу слотов последовательности.
 */
public final class AdaptiveColorsLayout implements LayoutManager {

    private final ColorsOrientationStrategy orientationStrategy;

    public AdaptiveColorsLayout(ColorsOrientationStrategy orientationStrategy) {
        if (orientationStrategy == null) {
            throw new IllegalArgumentException("Стратегия ориентации не задана");
        }
        this.orientationStrategy = orientationStrategy;
    }

    public ColorsOrientationStrategy orientationStrategy() {
        return orientationStrategy;
    }

    @Override
    public void addLayoutComponent(String name, Component comp) {
    }

    @Override
    public void removeLayoutComponent(Component comp) {
    }

    @Override
    public Dimension preferredLayoutSize(Container target) {
        return target instanceof SelectedColorsPanel panel ? panel.getPreferredSize() : new Dimension(0, 0);
    }

    @Override
    public Dimension minimumLayoutSize(Container target) {
        return target instanceof SelectedColorsPanel panel ? panel.getMinimumSize() : new Dimension(0, 0);
    }

    @Override
    public void layoutContainer(Container target) {
        if (!(target instanceof SelectedColorsPanel panel)) {
            return;
        }
        Insets in = panel.getInsets();
        int contentW = Math.max(0, panel.getWidth() - in.left - in.right);
        ColorSequence sequence = panel.sequence();
        MainColorsContainer main = panel.mainColors();
        MainColorsContainer.Orientation orientation = orientationStrategy.choose(contentW, sequence.getSlots().size());
        main.setOrientation(orientation);
        int mainW = orientation == MainColorsContainer.Orientation.WIDE
                ? MainColorsContainer.WIDE_WIDTH : MainColorsContainer.VERTICAL_WIDTH;
        int mainH = orientation == MainColorsContainer.Orientation.WIDE
                ? MainColorsContainer.WIDE_HEIGHT : MainColorsContainer.VERTICAL_HEIGHT;
        main.setBounds(in.left, in.top, mainW, mainH);
        int gap = ColorSequence.MAIN_TO_LIST_GAP;
        int seqX = in.left + mainW + gap;
        int seqW = Math.max(ColorSlot.SMALL_W, contentW - mainW - gap);
        int seqH = sequence.contentHeightForWidth(seqW);
        sequence.setBounds(seqX, in.top, seqW, seqH);
    }
}
