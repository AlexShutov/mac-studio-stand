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
    private final StandRenderPanel panel;
    private final Runnable onDockToggle;
    private Orientation orientation = Orientation.HORIZONTAL;
    private Layout layout;
    private boolean docked = true;
    private int hover = -1;
    private int pressed = -1;
    private int focusButton = -1;
    private boolean focusOwner;
    private boolean pressActive;
    private boolean handCursor;
    private boolean cursorInside;
    private int lastMouseX = -1;
    private int lastMouseY = -1;
    private int lastPointerHover = -1;
    private int lastPointerPressed = -1;
    private int lastPointerFocus = -1;

    public StandControlsBar(StandRenderPanel panel, Runnable onDockToggle) {
        if (panel == null) {
            throw new IllegalArgumentException("Панель визуализации не задана");
        }
        this.panel = panel;
        this.onDockToggle = onDockToggle;
        panel.installControls(this);
        installKeys();
        panel.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                focusOwner = true;
                focusButton = Math.max(0, focusButton);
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
        if (width <= 0 || height <= 0) {
            return;
        }
        Orientation next = StandControlsLayoutState.orientation(width, height, orientation);
        boolean changed = layout == null || next != orientation
                || layout.viewWidth() != width || layout.viewHeight() != height;
        if (!changed) {
            return;
        }
        orientation = next;
        layout = StandControlsLayoutState.layoutFor(orientation, width, height);
        panel.send(new StandCommand.SetUiControlsLayout(layout));
        hover = cursorInside ? layout.hitButton(lastMouseX, lastMouseY) : -1;
        pressed = -1;
        pressActive = false;
        updateCursor(hover >= 0);
        forcePointer();
    }

    /** ЛКМ по кнопке: фокус, pressed=hover=focus=hit, команда указателя; панель не начинает drag/pick. */
    public boolean mousePressed(MouseEvent e) {
        if (layout == null || e.getButton() != MouseEvent.BUTTON1) {
            return false;
        }
        int hit = layout.hitButton(e.getX(), e.getY());
        if (hit < 0) {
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
        int hit = layout == null ? -1 : layout.hitButton(e.getX(), e.getY());
        int released = pressed;
        pressed = -1;
        hover = hit;
        if (hit >= 0 && hit == released) {
            activateControl(hit);
        }
        updateCursor(hover >= 0);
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
        int hit = layout == null ? -1 : layout.hitButton(e.getX(), e.getY());
        hover = hit;
        updateCursor(hit >= 0);
        sendPointer();
    }

    /** Курсор покинул вьюшку: hover снят, курсор обычный. */
    public void mouseExited(MouseEvent e) {
        cursorInside = false;
        hover = -1;
        updateCursor(false);
        sendPointer();
    }

    /** Тултип кнопки под точкой или null вне кнопок. */
    public String toolTipAt(int x, int y) {
        if (layout == null) {
            return null;
        }
        int hit = layout.hitButton(x, y);
        if (hit < 0) {
            return null;
        }
        return StandControlsLayoutState.tooltip(hit, docked);
    }

    /** Ребёнок доступности для кнопки 0..3 (AccessibleRole.PUSH_BUTTON + AccessibleAction). */
    Accessible accessibleChild(int index) {
        if (index < 0 || index >= StandControlsLayoutState.BUTTON_COUNT) {
            return null;
        }
        return new AccessibleControl(index);
    }

    private void activateControl(int button) {
        if (button < 0 || button >= StandControlsLayoutState.BUTTON_COUNT) {
            return;
        }
        if (button == 3) {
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
        if (focusButton < 0) {
            focusButton = delta > 0 ? 0 : StandControlsLayoutState.BUTTON_COUNT - 1;
        } else {
            focusButton = Math.floorMod(focusButton + delta, StandControlsLayoutState.BUTTON_COUNT);
        }
        focusOwner = true;
        sendPointer();
    }

    private void activateFocused() {
        if (focusButton < 0) {
            focusButton = 0;
        }
        activateControl(focusButton);
    }

    private void installKeys() {
        InputMap input = panel.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap actions = panel.getActionMap();
        bind(input, actions, KeyEvent.VK_LEFT, "stand-ui-prev", () -> moveFocus(-1));
        bind(input, actions, KeyEvent.VK_UP, "stand-ui-prev", () -> moveFocus(-1));
        bind(input, actions, KeyEvent.VK_RIGHT, "stand-ui-next", () -> moveFocus(1));
        bind(input, actions, KeyEvent.VK_DOWN, "stand-ui-next", () -> moveFocus(1));
        bind(input, actions, KeyEvent.VK_ENTER, "stand-ui-activate", this::activateFocused);
        bind(input, actions, KeyEvent.VK_SPACE, "stand-ui-activate", this::activateFocused);
    }

    private static void bind(InputMap input, ActionMap actions, int key, String name, Runnable action) {
        input.put(KeyStroke.getKeyStroke(key, 0), name);
        actions.put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private void sendPointer() {
        int focus = focusOwner ? focusButton : -1;
        if (hover == lastPointerHover && pressed == lastPointerPressed && focus == lastPointerFocus) {
            return;
        }
        lastPointerHover = hover;
        lastPointerPressed = pressed;
        lastPointerFocus = focus;
        panel.send(new StandCommand.SetUiPointer(hover, pressed, focus));
    }

    private void forcePointer() {
        lastPointerHover = Integer.MIN_VALUE;
        lastPointerPressed = Integer.MIN_VALUE;
        lastPointerFocus = Integer.MIN_VALUE;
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
            return 1;
        }

        @Override
        public String getAccessibleActionDescription(int i) {
            return i == 0 ? getAccessibleName() : null;
        }

        @Override
        public boolean doAccessibleAction(int i) {
            if (i != 0) {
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
            return 0;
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
