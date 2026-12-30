package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * Кастомный layout-движок оркестратора {@link AdaptiveColumnPanel}: распределяет высоту между
 * фиксированными детьми и растягиваемой вьюхой и ведёт порядок деградации по приоритетам оси.
 * Свободный запас растягиваемой вьюхи расходуется первым (без изменения её шагов), затем шаги
 * фиксированных детей (например, шапка: подзаголовок → вся шапка), затем шаг масштабирования
 * растягиваемой вьюхи. При росте шаги восстанавливаются в обратном порядке; состояние —
 * детерминированная функция доступной высоты/ширины, поэтому осцилляции нет.
 */
public final class AdaptiveColumnLayout implements LayoutManager {

    /** Запись ребёнка оркестратора: приоритет деградации, растяжение и горизонтальная политика. */
    public static final class Node {
        final Component component;
        final Compressible compressible;
        final boolean stretch;
        final int verticalPriority;
        final int horizontalPriority;
        IntUnaryOperator horizontalPolicy;

        Node(Component component, Compressible compressible, boolean stretch, int verticalPriority,
             int horizontalPriority) {
            this.component = component;
            this.compressible = compressible;
            this.stretch = stretch;
            this.verticalPriority = verticalPriority;
            this.horizontalPriority = horizontalPriority;
        }
    }

    private final List<Node> nodes = new ArrayList<>();

    /** Регистрирует фиксированного ребёнка (высота — его preferred height текущего состояния). */
    public void addFixed(Component component, Compressible compressible, int verticalPriority) {
        nodes.add(new Node(requireComponent(component), compressible, false, verticalPriority, verticalPriority));
    }

    /** Регистрирует растягиваемого ребёнка (занимает остаток высоты контейнера). */
    public void addStretch(Component component, Compressible compressible, int verticalPriority) {
        for (Node node : nodes) {
            if (node.stretch) {
                throw new IllegalArgumentException("Растягиваемый ребёнок уже зарегистрирован");
            }
        }
        nodes.add(new Node(requireComponent(component), compressible, true, verticalPriority, verticalPriority));
    }

    /** Горизонтальная политика ребёнка: целевая ступень деградации по ширине контейнера. */
    public void setHorizontalPolicy(Component component, IntUnaryOperator policy) {
        for (Node node : nodes) {
            if (node.component == component) {
                node.horizontalPolicy = policy;
                return;
            }
        }
        throw new IllegalArgumentException("Ребёнок не зарегистрирован в оркестраторе");
    }

    private static Component requireComponent(Component component) {
        if (component == null) {
            throw new IllegalArgumentException("Ребёнок оркестратора не задан");
        }
        return component;
    }

    /** Число зарегистрированных детей. */
    public int nodeCount() {
        return nodes.size();
    }

    /** Сбрасывает регистрацию детей при перестройке дерева (dock↔compact). */
    public void clearNodes() {
        nodes.clear();
    }

    @Override
    public void addLayoutComponent(String name, Component comp) {
    }

    @Override
    public void removeLayoutComponent(Component comp) {
    }

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        return totalSize(parent, true);
    }

    @Override
    public Dimension minimumLayoutSize(Container parent) {
        return totalSize(parent, false);
    }

    private Dimension totalSize(Container parent, boolean preferred) {
        Insets in = parent.getInsets();
        int width = 0;
        int height = 0;
        for (Node node : nodes) {
            Dimension size = preferred ? node.component.getPreferredSize() : node.component.getMinimumSize();
            if (size == null) {
                continue;
            }
            width = Math.max(width, size.width);
            height += Math.max(0, size.height);
        }
        return new Dimension(width + in.left + in.right, height + in.top + in.bottom);
    }

    @Override
    public void layoutContainer(Container parent) {
        Insets in = parent.getInsets();
        int contentX = in.left;
        int contentY = in.top;
        int contentW = Math.max(0, parent.getWidth() - in.left - in.right);
        int contentH = Math.max(0, parent.getHeight() - in.top - in.bottom);
        syncHorizontal(contentW);
        Node fill = fillNode();
        if (fill == null) {
            int y = contentY;
            for (Node node : nodes) {
                int h = node.component.isVisible() ? node.component.getPreferredSize().height : 0;
                node.component.setBounds(contentX, y, contentW, h);
                y += h;
            }
            return;
        }
        Insets fillInsets = fill.component instanceof Container container
                ? container.getInsets() : new Insets(0, 0, 0, 0);
        int fillInsetsLR = fillInsets.left + fillInsets.right;
        int fillInsetsTB = fillInsets.top + fillInsets.bottom;
        int fillContentW = Math.max(0, contentW - fillInsetsLR);
        int threshold = fill.compressible == null ? 0 : fill.compressible.unstretchedExtent(
                Compressible.Axis.VERTICAL, fillContentW);
        int fixedHeight = fixedHeight();
        int fillExtent = contentH - fixedHeight - fillInsetsTB;

        restoreSteps(contentH, fill, fillInsetsTB, threshold);
        fixedHeight = fixedHeight();
        fillExtent = contentH - fixedHeight - fillInsetsTB;
        degradeSteps(contentH, fill, fillInsetsTB, threshold);

        fixedHeight = fixedHeight();
        int y = contentY;
        int fillY = contentY + fixedHeight;
        for (Node node : nodes) {
            if (node.stretch) {
                continue;
            }
            int h = node.component.isVisible() ? node.component.getPreferredSize().height : 0;
            node.component.setBounds(contentX, y, contentW, h);
            y += h;
        }
        int fillHeight = Math.max(0, contentH - fixedHeight);
        fill.component.setBounds(contentX, fillY, contentW, fillHeight);
    }

    private void syncHorizontal(int width) {
        if (width <= 0) {
            return;
        }
        List<Node> ordered = new ArrayList<>(nodes);
        ordered.sort(Comparator.comparingInt(node -> node.horizontalPriority));
        for (Node node : ordered) {
            if (node.horizontalPolicy == null || node.compressible == null) {
                continue;
            }
            int target = Math.max(0, node.horizontalPolicy.applyAsInt(width));
            int level = node.compressible.degradedLevel(Compressible.Axis.HORIZONTAL);
            while (level < target) {
                int released = node.compressible.applyNextStep(Compressible.Axis.HORIZONTAL);
                if (released <= 0) {
                    break;
                }
                level++;
            }
            while (level > target) {
                int occupied = node.compressible.restoreStep(Compressible.Axis.HORIZONTAL);
                if (occupied <= 0) {
                    break;
                }
                level--;
            }
        }
    }

    private void restoreSteps(int contentH, Node fill, int fillInsetsTB, int threshold) {
        List<Node> ordered = new ArrayList<>(nodes);
        ordered.sort(Comparator.comparingInt((Node node) -> node.verticalPriority).reversed());
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Node node : ordered) {
                if (node.compressible == null || !node.compressible.isDegraded(Compressible.Axis.VERTICAL)) {
                    continue;
                }
                int occupied = node.compressible.restoreStep(Compressible.Axis.VERTICAL);
                if (occupied <= 0) {
                    continue;
                }
                int newFixed = fixedHeight();
                int newFillExtent = contentH - newFixed - fillInsetsTB;
                if (!node.stretch && !fill.component.isVisible()) {
                    newFillExtent = contentH - newFixed - fillInsetsTB;
                }
                if (newFillExtent >= threshold) {
                    changed = true;
                    break;
                }
                node.compressible.applyNextStep(Compressible.Axis.VERTICAL);
            }
        }
    }

    private void degradeSteps(int contentH, Node fill, int fillInsetsTB, int threshold) {
        List<Node> ordered = new ArrayList<>(nodes);
        ordered.sort(Comparator.comparingInt(node -> node.verticalPriority));
        while (true) {
            int fixed = fixedHeight();
            int fillExtent = contentH - fixed - fillInsetsTB;
            if (fillExtent >= threshold) {
                return;
            }
            boolean applied = false;
            for (Node node : ordered) {
                if (node.stretch || node.compressible == null) {
                    continue;
                }
                if (node.compressible.nextStepRelease(Compressible.Axis.VERTICAL) <= 0) {
                    continue;
                }
                int released = node.compressible.applyNextStep(Compressible.Axis.VERTICAL);
                if (released > 0) {
                    applied = true;
                    break;
                }
            }
            if (applied) {
                continue;
            }
            if (fill.compressible == null || fill.compressible.isDegraded(Compressible.Axis.VERTICAL)
                    || fill.compressible.nextStepRelease(Compressible.Axis.VERTICAL) <= 0) {
                return;
            }
            if (fill.compressible.applyNextStep(Compressible.Axis.VERTICAL) <= 0) {
                return;
            }
        }
    }

    private Node fillNode() {
        for (Node node : nodes) {
            if (node.stretch) {
                return node;
            }
        }
        return null;
    }

    private int fixedHeight() {
        int height = 0;
        for (Node node : nodes) {
            if (node.stretch) {
                continue;
            }
            if (node.component.isVisible()) {
                height += Math.max(0, node.component.getPreferredSize().height);
            }
        }
        return height;
    }
}
