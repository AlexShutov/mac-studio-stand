package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.Component;
import java.awt.LayoutManager;
import java.util.function.IntUnaryOperator;

import javax.swing.JPanel;

/**
 * Вьюгруппа-оркестратор сжатия и деградации: упорядоченные дети с приоритетами осей,
 * собственный {@link AdaptiveColumnLayout}. Порядок и пороги живут здесь (и в политике
 * {@code ColorPickerLayoutState}); вьюхи сообщают только свои шаги через {@link Compressible}.
 */
public final class AdaptiveColumnPanel extends JPanel {

    private final AdaptiveColumnLayout engine;

    public AdaptiveColumnPanel() {
        this(new AdaptiveColumnLayout());
    }

    private AdaptiveColumnPanel(AdaptiveColumnLayout engine) {
        super(engine);
        this.engine = engine;
        setOpaque(false);
    }

    public AdaptiveColumnLayout layoutEngine() {
        return engine;
    }

    /** Добавляет фиксированного ребёнка с приоритетом деградации (меньше — деградирует раньше). */
    public void addFixed(Component child, Compressible compressible, int verticalPriority) {
        engine.addFixed(child, compressible, verticalPriority);
        add(child);
    }

    /** Добавляет растягиваемого ребёнка (остаток высоты) с приоритетом деградации. */
    public void addStretch(Component child, Compressible compressible, int verticalPriority) {
        engine.addStretch(child, compressible, verticalPriority);
        add(child);
    }

    /** Задаёт горизонтальную политику ребёнка: ступень деградации как функция ширины контейнера. */
    public void setHorizontalPolicy(Component child, IntUnaryOperator policy) {
        engine.setHorizontalPolicy(child, policy);
    }

    /** LayoutManager оркестратора (для проверок и встраивания). */
    public LayoutManager adaptiveLayout() {
        return engine;
    }

    /** Очищает регистрацию и детей перед перестройкой дерева (dock↔compact). */
    public void removeAllChildren() {
        engine.clearNodes();
        removeAll();
    }
}
