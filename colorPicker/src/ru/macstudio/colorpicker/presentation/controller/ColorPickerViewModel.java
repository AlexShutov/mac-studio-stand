package ru.macstudio.colorpicker.presentation.controller;

import java.util.List;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.HighlightState;
import ru.macstudio.colorpicker.domain.model.HsvColor;
import ru.macstudio.colorpicker.domain.model.MainColorRole;

/**
 * Неизменяемый снимок состояния для отрисовки окна. Контроллер создаёт новый экземпляр
 * после каждого действия; окно только отображает снимок и не мутирует домен.
 * Основные цвета представлены упорядоченным списком 5 ролей с флагом выделения MAIN(role).
 */
public record ColorPickerViewModel(
        List<MainColorView> mainColors,
        MainColorRole activeMainRole,
        AppColor editedColor,
        List<AppColor> selectedColors,
        boolean mainSelected,
        int selectedSmallIndex,
        HsvColor hsv,
        boolean fallbackCycle,
        int cycleLength,
        List<Assignment.Entry> assignment,
        List<AppColor> paletteColors,
        String locationDescription,
        boolean canClearSelected,
        boolean newSlotSelected,
        AppColor pendingColor,
        HighlightState highlight) {

    /** Основной цвет одной роли: роль, её цвет и признак ICE-выделения (только для MAIN(role)). */
    public record MainColorView(MainColorRole role, AppColor color, boolean selected) {
        public MainColorView {
            if (role == null) {
                throw new IllegalArgumentException("Роль основного цвета не задана");
            }
            if (color == null) {
                throw new IllegalArgumentException("Цвет роли не задан");
            }
        }

        public String title() {
            return role.title();
        }

        public String glyph() {
            return role.glyph();
        }
    }

    public ColorPickerViewModel {
        mainColors = mainColors == null ? List.of() : List.copyOf(mainColors);
        selectedColors = selectedColors == null ? List.of() : List.copyOf(selectedColors);
        assignment = assignment == null ? List.of() : List.copyOf(assignment);
        paletteColors = paletteColors == null ? List.of() : List.copyOf(paletteColors);
        if (activeMainRole == null) {
            activeMainRole = MainColorRole.DEFAULT;
        }
        if (!newSlotSelected) {
            pendingColor = null;
        }
        if (highlight == null) {
            highlight = HighlightState.NONE;
        }
    }

    /** Основной цвет активной роли (совместимый доступ для статусов и тестов). */
    public AppColor mainColor() {
        MainColorView view = mainView(activeMainRole);
        return view == null ? editedColor : view.color();
    }

    public MainColorView mainView(MainColorRole role) {
        for (MainColorView view : mainColors) {
            if (view.role() == role) {
                return view;
            }
        }
        return null;
    }

    public boolean mainRoleSelected(MainColorRole role) {
        MainColorView view = mainView(role);
        return view != null && view.selected();
    }

    /** Правка пикера/полей сейчас меняет основной слот роли (MAIN или NONE), а не SMALL/NEW. */
    public boolean editingMain() {
        return !newSlotSelected && selectedSmallIndex < 0;
    }
}
