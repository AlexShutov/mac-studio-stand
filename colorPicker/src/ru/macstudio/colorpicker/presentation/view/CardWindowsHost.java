package ru.macstudio.colorpicker.presentation.view;

import java.awt.Frame;
import java.util.function.Consumer;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;

/**
 * Хост трёх независимых окон карточек («Цвет», «Палитра проекта», «Назначение цветов окон 1–44»):
 * создаёт карточки-дубликаты и их {@link CardWindowHost}, переключает/закрывает окна по запросу,
 * синхронизирует дубликаты по снимку контроллера (цвет/HSV, палитра и подсветка, назначение),
 * обновляет тему/иконки всех окон и утилизирует их только при закрытии главного окна.
 */
public final class CardWindowsHost {
    private final ColorPickerCard dialogColorCard;
    private final PaletteCard dialogPaletteCard;
    private final AssignmentCard dialogAssignmentCard;
    private final CardWindowHost colorDetailHost;
    private final CardWindowHost paletteWindowHost;
    private final CardWindowHost assignmentWindowHost;
    private Consumer<Boolean> onDetailsOpenChanged;
    private Consumer<Boolean> onPaletteOpenChanged;
    private Consumer<Boolean> onAssignmentOpenChanged;

    public CardWindowsHost(Frame owner, ColorPickerController controller, ColorPickerViewModel vm,
                           boolean allowAssignment) {
        if (controller == null) {
            throw new IllegalArgumentException("Контроллер не задан");
        }
        dialogColorCard = new ColorPickerCard(controller);
        dialogPaletteCard = new PaletteCard(vm.paletteColors());
        dialogPaletteCard.setOnColorChanged(controller::onPaletteColorPicked);
        dialogAssignmentCard = allowAssignment ? new AssignmentCard(vm) : null;
        colorDetailHost = new CardWindowHost(owner, "Цвет", dialogColorCard);
        paletteWindowHost = new CardWindowHost(owner, "Палитра проекта", dialogPaletteCard);
        assignmentWindowHost = dialogAssignmentCard == null ? null
                : new CardWindowHost(owner, "Назначение цветов окон 1–44", dialogAssignmentCard);
        colorDetailHost.setOnOpenChanged(open -> {
            if (onDetailsOpenChanged != null) {
                onDetailsOpenChanged.accept(open);
            }
        });
        paletteWindowHost.setOnOpenChanged(open -> {
            if (onPaletteOpenChanged != null) {
                onPaletteOpenChanged.accept(open);
            }
        });
        if (assignmentWindowHost != null) {
            assignmentWindowHost.setOnOpenChanged(open -> {
                if (onAssignmentOpenChanged != null) {
                    onAssignmentOpenChanged.accept(open);
                }
            });
        }
    }

    /** Синхронизация дубликатов карточек в независимых окнах по снимку контроллера. */
    public static void syncCardWindows(ColorPickerCard dialogColor, PaletteCard dialogPalette,
                                       AssignmentCard dialogAssignment, ColorPickerViewModel vm) {
        if (vm == null) {
            return;
        }
        if (dialogColor != null) {
            dialogColor.showEditedColor(vm.editedColor(), vm.hsv(),
                    vm.editingMain() ? vm.activeMainRole() : null);
        }
        if (dialogPalette != null) {
            dialogPalette.showColor(vm.hsv());
            dialogPalette.showHighlight(vm.highlight().paletteIndex());
        }
        if (dialogAssignment != null) {
            dialogAssignment.update(vm);
        }
    }

    /** Синхронизация собственных диалоговых дубликатов по текущему снимку контроллера. */
    public void sync(ColorPickerViewModel vm) {
        syncCardWindows(dialogColorCard, dialogPaletteCard, dialogAssignmentCard, vm);
    }

    public ColorPickerCard dialogColorCard() {
        return dialogColorCard;
    }

    public PaletteCard dialogPaletteCard() {
        return dialogPaletteCard;
    }

    public AssignmentCard dialogAssignmentCard() {
        return dialogAssignmentCard;
    }

    public CardWindowHost colorDetailHost() {
        return colorDetailHost;
    }

    public CardWindowHost paletteWindowHost() {
        return paletteWindowHost;
    }

    public CardWindowHost assignmentWindowHost() {
        return assignmentWindowHost;
    }

    public void setOnDetailsOpenChanged(Consumer<Boolean> listener) {
        onDetailsOpenChanged = listener;
    }

    public void setOnPaletteOpenChanged(Consumer<Boolean> listener) {
        onPaletteOpenChanged = listener;
    }

    public void setOnAssignmentOpenChanged(Consumer<Boolean> listener) {
        onAssignmentOpenChanged = listener;
    }

    public boolean isDetailsOpen() {
        return colorDetailHost.isOpen();
    }

    public boolean isPaletteOpen() {
        return paletteWindowHost.isOpen();
    }

    public boolean isAssignmentOpen() {
        return assignmentWindowHost != null && assignmentWindowHost.isOpen();
    }

    public void setDetailsOpen(boolean open) {
        colorDetailHost.setOpen(open);
    }

    public void setPaletteOpen(boolean open) {
        paletteWindowHost.setOpen(open);
    }

    public void setAssignmentOpen(boolean open) {
        if (assignmentWindowHost != null) {
            assignmentWindowHost.setOpen(open);
        }
    }

    public void toggleDetailsWindow() {
        colorDetailHost.toggle();
    }

    public void togglePaletteWindow() {
        paletteWindowHost.toggle();
    }

    public void toggleAssignmentWindow() {
        if (assignmentWindowHost != null) {
            assignmentWindowHost.toggle();
        }
    }

    /**
     * Закрывает окна, чьи кнопки недоступны в текущем состоянии раскладки (скрытие без dispose):
     * палитра при !paletteAvailable, назначение при !assignmentAvailable, детали при !detailsAllowed.
     */
    public void closeUnavailable(boolean paletteAvailable, boolean assignmentAvailable, boolean detailsAllowed) {
        if (!paletteAvailable && paletteWindowHost.isOpen()) {
            paletteWindowHost.setOpen(false);
        }
        if (assignmentWindowHost != null && !assignmentAvailable && assignmentWindowHost.isOpen()) {
            assignmentWindowHost.setOpen(false);
        }
        if (!detailsAllowed && colorDetailHost.isOpen()) {
            colorDetailHost.setOpen(false);
        }
    }

    /** Обновление темы/иконок всех окон карточек; содержимое и синхронизация сохраняются. */
    public void applyThemeAndRefresh() {
        colorDetailHost.applyThemeAndRefresh();
        paletteWindowHost.applyThemeAndRefresh();
        if (assignmentWindowHost != null) {
            assignmentWindowHost.applyThemeAndRefresh();
        }
    }

    /** Скрывает и уничтожает окна карточек: только при закрытии главного окна. */
    public void dispose() {
        colorDetailHost.dispose();
        paletteWindowHost.dispose();
        if (assignmentWindowHost != null) {
            assignmentWindowHost.dispose();
        }
    }
}
