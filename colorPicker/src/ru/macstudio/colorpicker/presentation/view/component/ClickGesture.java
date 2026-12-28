package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.event.MouseEvent;

import javax.swing.SwingUtilities;

/**
 * Распознавание клика по паре press/release с порогом смещения курсора.
 * На macOS AWT не гарантирует mouseClicked (JDK-8218421): при малейшем смещении
 * курсора трекпада между нажатием и отпусканием событие теряется, поэтому клик
 * определяется по mousePressed + mouseReleased в пределах 4 px.
 */
public final class ClickGesture {
    public static final int MAX_MOVE = 4;
    private int pressX;
    private int pressY;
    private boolean armed;

    /** Запомнить точку нажатия левой кнопки. Вызывать из mousePressed. */
    public void pressed(MouseEvent e) {
        armed = e != null && SwingUtilities.isLeftMouseButton(e);
        if (armed) {
            pressX = e.getX();
            pressY = e.getY();
        }
    }

    /** true, если отпускание левой кнопки в пределах 4 px от нажатия и внутри компонента. Вызывать из mouseReleased. */
    public boolean released(MouseEvent e) {
        if (!armed || e == null || !SwingUtilities.isLeftMouseButton(e)) {
            armed = false;
            return false;
        }
        armed = false;
        if (e.getComponent() != null && !e.getComponent().contains(e.getPoint())) {
            return false;
        }
        return Math.abs(e.getX() - pressX) <= MAX_MOVE && Math.abs(e.getY() - pressY) <= MAX_MOVE;
    }

    /** Координата X нажатия, запомненная в {@link #pressed(MouseEvent)}. */
    public int pressX() {
        return pressX;
    }

    /** Координата Y нажатия, запомненная в {@link #pressed(MouseEvent)}. */
    public int pressY() {
        return pressY;
    }
}
