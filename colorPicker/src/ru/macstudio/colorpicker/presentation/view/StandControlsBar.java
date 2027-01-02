package ru.macstudio.colorpicker.presentation.view;

import java.awt.Cursor;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleAction;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.accessibility.AccessibleState;
import javax.accessibility.AccessibleStateSet;
import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;
import ru.macstudio.colorpicker.presentation.controller.StandCommand;
import ru.macstudio.colorpicker.presentation.controller.StandControlButton;
import ru.macstudio.colorpicker.presentation.controller.StandControlsLayoutState;
import ru.macstudio.colorpicker.presentation.controller.StandControlsLayoutState.Layout;
import ru.macstudio.colorpicker.presentation.controller.StandControlsLayoutState.Orientation;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StandRotationState;

/**
 * Не-Component владелец ввода GL-панели кнопок: раскладка/гистерезис, мышь, клавиатура,
 * фокус, тултипы, курсор и доступность. Рисунок панели делает GL-движок по командам панели.
 */
public final class StandControlsBar {
    private static final int FOCUS_DELTA_PREV = -1;
    private static final int FOCUS_DELTA_NONE = 0;
    private static final int FOCUS_DELTA_NEXT = 1;
    private static final int MIN_VIEW_DIMENSION = 1;
    private static final String ACTION_PREV = "stand-ui-prev";
    private static final String ACTION_NEXT = "stand-ui-next";
    private static final String ACTION_ACTIVATE = "stand-ui-activate";
    private static final int NO_MODIFIERS = 0;
    private static final int POINTER_UNSET = Integer.MIN_VALUE;
    private static final int ACCESSIBLE_ACTION_FIRST = 0;
    private static final int ACCESSIBLE_ACTION_COUNT = 1;
    private static final int NO_ACCESSIBLE_CHILDREN = 0;
    private static final int NO_BUTTON = StandControlsLayoutState.NO_BUTTON;

    private final StandRenderPanel panel;
    private final Runnable onDockToggle;
    private final StandControlsLayoutState layoutState;
    private Orientation orientation = Orientation.HORIZONTAL;
    private Layout layout;
    private boolean docked = true;
    private int hover = NO_BUTTON;
    private int pressed = NO_BUTTON;
    private int focusButton = NO_BUTTON;
    private boolean focusOwner;
    private boolean pressActive;
    private boolean handCursor;
    private boolean cursorInside;
    private int lastMouseX = NO_BUTTON;
    private int lastMouseY = NO_BUTTON;
    private int lastPointerHover = NO_BUTTON;
    private int lastPointerPressed = NO_BUTTON;
    private int lastPointerFocus = NO_BUTTON;

    public StandControlsBar(StandRenderPanel panel, Runnable onDockToggle) {
        this(panel, onDockToggle, panel == null ? StandControlsMetrics.defaults() : panel.metrics());
    }

    public StandControlsBar(StandRenderPanel panel, Runnable onDockToggle, StandControlsMetrics metrics) {
        if (panel == null) {
            throw new IllegalArgumentException("Панель визуализации не задана");
        }
        this.panel = panel;
        this.onDockToggle = onDockToggle;
        this.layoutState = new StandControlsLayoutState(metrics == null ? panel.metrics() : metrics);
        panel.installControls(this);
        installKeys();
        panel.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                focusOwner = true;
                focusButton = Math.max(StandControlsLayoutState.BUTTON_TOGGLE, focusButton);
                sendPointer();
            }

            @Override
            public void focusLost(FocusEvent e) {
                focusOwner = false;
                sendPointer();
            }
        });
    }

    /** Текущая раскладка панели (null до первого resize). */
    public Layout layout() {
        return layout;
    }

    public boolean isDocked() {
        return docked;
    }

    /** Пристыковка изменилась: тултип/имя dock и GL-команда состояния. */
    public void setDocked(boolean docked) {
        if (this.docked == docked) {
            return;
        }
        this.docked = docked;
        panel.send(new StandCommand.SetUiDocked(docked));
    }

    /** Размер вьюшки изменился: пересчёт ориентации/раскладки, hover по последнему курсору. */
    public void viewResized(int width, int height) {
        if (width < MIN_VIEW_DIMENSION || height < MIN_VIEW_DIMENSION) {
            return;
        }
        Orientation next = layoutState.orientation(width, height, orientation);
        boolean changed = layout == null || next != orientation
                || layout.viewWidth() != width || layout.viewHeight() != height;
        if (!changed) {
            return;
        }
        orientation = next;
        layout = layoutState.layoutFor(orientation, width, height);
        panel.send(new StandCommand.SetUiControlsLayout(layout));
        hover = cursorInside ? layout.hitButton(lastMouseX, lastMouseY) : NO_BUTTON;
        pressed = NO_BUTTON;
        pressActive = false;
        updateCursor(hover != NO_BUTTON);
        forcePointer();
    }

    /** ЛКМ по кнопке: фокус, pressed=hover=focus=hit, команда указателя; панель не начинает drag/pick. */
    public boolean mousePressed(MouseEvent e) {
        if (layout == null || e.getButton() != MouseEvent.BUTTON1) {
            return false;
        }
        int hit = layout.hitButton(e.getX(), e.getY());
        if (hit == NO_BUTTON) {
            return false;
        }
        panel.requestFocusInWindow();
        focusOwner = true;
        focusButton = hit;
        pressActive = true;
        hover = hit;
        pressed = hit;
        updateCursor(true);
        sendPointer();
        return true;
    }

    /** Отпускание после нажатия на кнопке: активация при отпускании над той же кнопкой. */
    public boolean mouseReleased(MouseEvent e) {
        if (!pressActive) {
            return false;
        }
        pressActive = false;
        int hit = layout == null ? NO_BUTTON : layout.hitButton(e.getX(), e.getY());
        int released = pressed;
        pressed = NO_BUTTON;
        hover = hit;
        if (hit != NO_BUTTON && hit == released) {
            activateControl(hit);
        }
        updateCursor(hover != NO_BUTTON);
        sendPointer();
        return true;
    }

    /** Драг после нажатия на кнопке: только обновляет hover. */
    public boolean pressActive() {
        return pressActive;
    }

    public void mouseDragged(MouseEvent e) {
        if (layout == null) {
            return;
        }
        cursorInside = true;
        lastMouseX = e.getX();
        lastMouseY = e.getY();
        hover = layout.hitButton(e.getX(), e.getY());
        sendPointer();
    }

    /** Движение мыши: hover, курсор HAND/DEFAULT и команда указателя только при смене. */
    public void mouseMoved(MouseEvent e) {
        cursorInside = true;
        lastMouseX = e.getX();
        lastMouseY = e.getY();
        int hit = layout == null ? NO_BUTTON : layout.hitButton(e.getX(), e.getY());
        hover = hit;
        updateCursor(hit != NO_BUTTON);
        sendPointer();
    }

    /** Курсор покинул вьюшку: hover снят, курсор обычный. */
    public void mouseExited(MouseEvent e) {
        cursorInside = false;
        hover = NO_BUTTON;
        updateCursor(false);
        sendPointer();
    }

    /** Тултип кнопки под точкой или null вне кнопок. */
    public String toolTipAt(int x, int y) {
        if (layout == null) {
            return null;
        }
        int hit = layout.hitButton(x, y);
        if (hit == NO_BUTTON) {
            return null;
        }
        return StandControlsLayoutState.tooltip(hit, docked);
    }

    /** Ребёнок доступности для кнопки 0..3 (AccessibleRole.PUSH_BUTTON + AccessibleAction). */
    Accessible accessibleChild(int index) {
        if (index < StandControlsLayoutState.BUTTON_TOGGLE || index >= StandControlsLayoutState.BUTTON_COUNT) {
            return null;
        }
        return new AccessibleControl(index);
    }

    private void activateControl(int button) {
        if (button < StandControlsLayoutState.BUTTON_TOGGLE || button >= StandControlsLayoutState.BUTTON_COUNT) {
            return;
        }
        if (button == StandControlsLayoutState.BUTTON_DOCK) {
            if (onDockToggle != null) {
                onDockToggle.run();
            }
            return;
        }
        StandControlButton control = StandControlButton.values()[button];
        StandCommand command = StandRenderViewState.commandFor(control, panel.rotationState());
        if (command != null) {
            panel.send(command);
        }
    }

    private void moveFocus(int delta) {
        if (focusButton == NO_BUTTON) {
            focusButton = delta > FOCUS_DELTA_NONE
                    ? StandControlsLayoutState.BUTTON_TOGGLE : StandControlsLayoutState.BUTTON_DOCK;
        } else {
            focusButton = Math.floorMod(focusButton + delta, StandControlsLayoutState.BUTTON_COUNT);
        }
        focusOwner = true;
        sendPointer();
    }

    private void activateFocused() {
        if (focusButton == NO_BUTTON) {
            focusButton = StandControlsLayoutState.BUTTON_TOGGLE;
        }
        activateControl(focusButton);
    }

    private void installKeys() {
        InputMap input = panel.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap actions = panel.getActionMap();
        bind(input, actions, KeyEvent.VK_LEFT, ACTION_PREV, () -> moveFocus(FOCUS_DELTA_PREV));
        bind(input, actions, KeyEvent.VK_UP, ACTION_PREV, () -> moveFocus(FOCUS_DELTA_PREV));
        bind(input, actions, KeyEvent.VK_RIGHT, ACTION_NEXT, () -> moveFocus(FOCUS_DELTA_NEXT));
        bind(input, actions, KeyEvent.VK_DOWN, ACTION_NEXT, () -> moveFocus(FOCUS_DELTA_NEXT));
        bind(input, actions, KeyEvent.VK_ENTER, ACTION_ACTIVATE, this::activateFocused);
        bind(input, actions, KeyEvent.VK_SPACE, ACTION_ACTIVATE, this::activateFocused);
    }

    private static void bind(InputMap input, ActionMap actions, int key, String name, Runnable action) {
        input.put(KeyStroke.getKeyStroke(key, NO_MODIFIERS), name);
        actions.put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private void sendPointer() {
        int focus = focusOwner ? focusButton : NO_BUTTON;
        if (hover == lastPointerHover && pressed == lastPointerPressed && focus == lastPointerFocus) {
            return;
        }
        lastPointerHover = hover;
        lastPointerPressed = pressed;
        lastPointerFocus = focus;
        panel.send(new StandCommand.SetUiPointer(hover, pressed, focus));
    }

    private void forcePointer() {
        lastPointerHover = POINTER_UNSET;
        lastPointerPressed = POINTER_UNSET;
        lastPointerFocus = POINTER_UNSET;
        sendPointer();
    }

    private void updateCursor(boolean hand) {
        if (handCursor == hand) {
            return;
        }
        handCursor = hand;
        panel.setCursor(Cursor.getPredefinedCursor(hand ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    private final class AccessibleControl extends AccessibleContext implements Accessible, AccessibleAction {
        private final int index;

        AccessibleControl(int index) {
            this.index = index;
        }

        @Override
        public AccessibleContext getAccessibleContext() {
            return this;
        }

        @Override
        public java.util.Locale getLocale() {
            return panel.getLocale();
        }

        @Override
        public String getAccessibleName() {
            StandRotationState state = panel.rotationState();
            return StandControlsLayoutState.name(index, docked, state != null && state.rotating());
        }

        @Override
        public AccessibleRole getAccessibleRole() {
            return AccessibleRole.PUSH_BUTTON;
        }

        @Override
        public AccessibleStateSet getAccessibleStateSet() {
            AccessibleStateSet states = new AccessibleStateSet();
            if (focusOwner && focusButton == index) {
                states.add(AccessibleState.FOCUSED);
            }
            if (pressActive && pressed == index) {
                states.add(AccessibleState.PRESSED);
            }
            return states;
        }

        @Override
        public AccessibleAction getAccessibleAction() {
            return this;
        }

        @Override
        public int getAccessibleActionCount() {
            return ACCESSIBLE_ACTION_COUNT;
        }

        @Override
        public String getAccessibleActionDescription(int i) {
            return i == ACCESSIBLE_ACTION_FIRST ? getAccessibleName() : null;
        }

        @Override
        public boolean doAccessibleAction(int i) {
            if (i != ACCESSIBLE_ACTION_FIRST) {
                return false;
            }
            if (SwingUtilities.isEventDispatchThread()) {
                activateControl(index);
            } else {
                SwingUtilities.invokeLater(() -> activateControl(index));
            }
            return true;
        }

        @Override
        public Accessible getAccessibleParent() {
            return panel;
        }

        @Override
        public int getAccessibleChildrenCount() {
            return NO_ACCESSIBLE_CHILDREN;
        }

        @Override
        public Accessible getAccessibleChild(int i) {
            return null;
        }

        @Override
        public int getAccessibleIndexInParent() {
            return index;
        }
    }
}
