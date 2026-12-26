package ru.macstudio.colorpicker.presentation.controller;

import java.util.List;
import java.util.Locale;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.MainColorRole;
import ru.macstudio.colorpicker.domain.model.StandGeometry;

/** Логика визуализации без Swing и GL: палитра, цель клика, маппинг кнопок, распознавание клика. */
public final class StandRenderViewState {
    private StandRenderViewState() {
    }

    public enum Kind { NONE, MAIN, SMALL }

    /** Клик по вырезу: MAIN — править основную роль, SMALL — править цвет списка с индексом colorIndex. */
    public record ClickTarget(Kind kind, MainColorRole role, int colorIndex) {
    }

    /** 50 цветов ARGB по id части (0 = не светится): [2..45] окна, [46..49] знаки. */
    public static int[] palette(ColorPickerViewModel vm) {
        int[] colors = new int[StandGeometry.ID_COUNT];
        if (vm == null) {
            return colors;
        }
        List<Assignment.Entry> entries = vm.assignment();
        for (int window = 1; window <= Assignment.WINDOW_COUNT && window <= entries.size(); window++) {
            colors[StandGeometry.ID_WINDOW_FIRST + window - 1] = argb(entries.get(window - 1).color());
        }
        for (MainColorRole role : MainColorRole.values()) {
            int id = StandGeometry.signId(role);
            ColorPickerViewModel.MainColorView view = vm.mainView(role);
            if (id > 0 && view != null) {
                colors[id] = argb(view.color());
            }
        }
        return colors;
    }

    /** Что править после клика по части id. */
    public static ClickTarget clickTarget(int id, ColorPickerViewModel vm) {
        if (vm == null || id < StandGeometry.ID_WINDOW_FIRST || id > StandGeometry.ID_SIGN_LAST) {
            return new ClickTarget(Kind.NONE, null, -1);
        }
        if (id <= StandGeometry.ID_WINDOW_LAST) {
            if (vm.fallbackCycle()) {
                return new ClickTarget(Kind.MAIN, MainColorRole.BACKLIGHT, -1);
            }
            int window = id - StandGeometry.ID_WINDOW_FIRST + 1;
            int index = vm.assignment().get(window - 1).colorIndexInCycle();
            if (index < 0 || index >= vm.selectedColors().size()) {
                return new ClickTarget(Kind.NONE, null, -1);
            }
            return new ClickTarget(Kind.SMALL, null, index);
        }
        return new ClickTarget(Kind.MAIN, StandGeometry.signRole(id), -1);
    }

    /** Команда для кнопки в текущем состоянии; null для DOCK (док обрабатывает панель, а не движок). */
    public static StandCommand commandFor(StandControlButton button, StandRotationState state) {
        boolean rotating = state != null && state.rotating();
        return switch (button) {
            case TOGGLE_ROTATION -> rotating ? new StandCommand.Stop() : new StandCommand.Resume();
            case LEFT -> rotating ? new StandCommand.SetDirection(false) : new StandCommand.Step(false);
            case RIGHT -> rotating ? new StandCommand.SetDirection(true) : new StandCommand.Step(true);
            case DOCK -> null;
        };
    }

    /** Клик (а не поворот): кнопку отпустили в пределах 400 мс и сдвиг не больше 4 px. */
    public static boolean isClick(int dx, int dy, long dtMs) {
        return dtMs <= 400 && Math.abs(dx) <= 4 && Math.abs(dy) <= 4;
    }

    /** Человеческое имя части: «Угол 2 · окно 07» или «Знак ∞». */
    public static String describe(int id) {
        if (id >= StandGeometry.ID_WINDOW_FIRST && id <= StandGeometry.ID_WINDOW_LAST) {
            int window = id - StandGeometry.ID_WINDOW_FIRST + 1;
            return "Угол " + Assignment.cornerOf(window) + " · окно "
                    + String.format(Locale.ROOT, "%02d", Assignment.windowInCorner(window));
        }
        if (id >= StandGeometry.ID_SIGN_FIRST && id <= StandGeometry.ID_SIGN_LAST) {
            return "Знак " + StandGeometry.signRole(id).glyph();
        }
        return "";
    }

    private static int argb(AppColor color) {
        return color == null ? 0 : 0xFF000000 | (color.r << 16) | (color.g << 8) | color.b;
    }
}
