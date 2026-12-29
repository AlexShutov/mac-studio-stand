package ru.macstudio.colorpicker.presentation.controller;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.HsvColor;
import ru.macstudio.colorpicker.domain.model.MainColorRole;
import ru.macstudio.colorpicker.domain.service.AssignmentService;
import ru.macstudio.colorpicker.domain.service.ColorSelectionService;
import ru.macstudio.colorpicker.domain.service.HighlightPolicy;
import ru.macstudio.colorpicker.domain.service.HighlightService;
import ru.macstudio.colorpicker.domain.service.PaletteService;
import ru.macstudio.colorpicker.presentation.view.ColorPickerView;

/**
 * Презентационная логика без Swing/AWT: действия пользователя вызывают доменные сервисы,
 * формируют неизменяемый {@link ColorPickerViewModel} и {@link StatusMessage}, синхронно
 * сохраняют состояние через сервис выбора. Окно только отрисовывает снимок и статус.
 */
public final class ColorPickerController {

    private final ColorSelectionService selection;
    private final PaletteService paletteService;
    private final AssignmentService assignmentService;
    private final ColorSelectionService.LoadResult loadResult;
    private final HighlightService highlightService;

    private ColorPickerView view;
    private ColorPickerViewModel viewModel;
    private StatusMessage status;
    private HsvColor hsv;

    public ColorPickerController(ColorSelectionService selection, PaletteService paletteService,
                                 AssignmentService assignmentService, ColorSelectionService.LoadResult loadResult) {
        this(selection, paletteService, assignmentService, loadResult, new HighlightService());
    }

    public ColorPickerController(ColorSelectionService selection, PaletteService paletteService,
                                 AssignmentService assignmentService, ColorSelectionService.LoadResult loadResult,
                                 HighlightService highlightService) {
        if (selection == null) {
            throw new IllegalArgumentException("Сервис выбора не задан");
        }
        if (paletteService == null) {
            throw new IllegalArgumentException("Сервис палитры не задан");
        }
        if (assignmentService == null) {
            throw new IllegalArgumentException("Сервис назначения не задан");
        }
        if (highlightService == null) {
            throw new IllegalArgumentException("Сервис выделения не задан");
        }
        this.selection = selection;
        this.paletteService = paletteService;
        this.assignmentService = assignmentService;
        this.loadResult = loadResult;
        this.highlightService = highlightService;
        ColorState st = selection.state();
        AppColor active = st.getMainColor(st.activeMainRole());
        this.hsv = HsvColor.fromRgb(active.r, active.g, active.b);
        this.viewModel = buildViewModel();
        this.status = initialStatus();
    }

    /** Подключает окно (view) и сразу отрисовывает текущее состояние и статус. */
    public void attachView(ColorPickerView view) {
        this.view = view;
        if (view != null) {
            view.render(viewModel);
            view.showStatus(status);
        }
    }

    public ColorPickerViewModel viewModel() {
        return viewModel;
    }

    public StatusMessage status() {
        return status;
    }

    // ------------------------------------------------------------- действия

    /**
     * Клик по свотчу палитры проекта (совместимый вход для тестов/старых вызовов):
     * палитра ведёт себя как обычный ColorPicker и меняет текущий выбранный слот.
     */
    public void onPaletteSwatchClicked(AppColor preset) {
        if (preset == null) {
            return;
        }
        float[] h = HsvColor.rgbToHsv(preset.r, preset.g, preset.b);
        onPaletteColorPicked(preset, new HsvColor(h[0], h[1], h[2]));
    }

    /**
     * Событие палитры проекта как вью-пикера {@link ru.macstudio.colorpicker.presentation.view.component.ColorPicker}:
     * меняет тот же текущий слот, что и прямоугольный/hex-пикеры, не сбрасывая выделение
     * (MAIN(role)/SMALL/NEW); пресеты палитры неизменяемы.
     */
    public void onPaletteColorPicked(AppColor preset, HsvColor pickerHsv) {
        if (preset == null || pickerHsv == null) {
            return;
        }
        hsv = new HsvColor(clamp(pickerHsv.hue(), 0f, 360f),
                clamp(pickerHsv.saturation(), 0f, 1f),
                clamp(pickerHsv.value(), 0f, 1f));
        ColorSelectionService.SlotEdit change = selection.editSelectedSlot(preset);
        render();
        if (change.changed()) {
            String msg = actionMessage(change) + " · из палитры проекта";
            if (change.target() == ColorSelectionService.EditTarget.PENDING) {
                setStatus(StatusMessage.info(msg + " — новый цвет ещё не добавлен в список"));
            } else {
                persistNow(msg);
            }
        }
    }

    /** Клик по основному слоту роли: выделение MAIN(role); роль становится активной целью правки. */
    public void onMainSwatchClicked(MainColorRole role) {
        if (role == null) {
            return;
        }
        AppColor chosen = selection.selectMain(role);
        syncHsvFromColor(chosen);
        render();
        setStatus(StatusMessage.info("Выделен основной слот «" + role.title()
                + "» — правки пикера меняют цвет этой роли"));
    }

    /** Совместимый вход без роли: выделяет активную (последнюю выбранную) основную роль. */
    public void onBigSwatchClicked() {
        onMainSwatchClicked(selection.state().activeMainRole());
    }

    /** Клик по маленькому свотчу: делает его редактируемым; цвета и файл не меняются. */
    public void onSelectedSwatchClicked(int index) {
        AppColor chosen = selection.selectSmall(index);
        if (chosen == null) {
            return;
        }
        int total = selection.state().getSelectedColors().size();
        syncHsvFromColor(chosen);
        render();
        setStatus(StatusMessage.info("Выделен цвет позиции " + (index + 1) + " из " + total
                + " — правки пикера меняют его"));
    }

    /**
     * Клик по пустому последнему слоту в покое: выбирает его как «новый цвет» (pending, NEW),
     * начальный цвет — последний элемент списка, а если список пуст — цвет активной основной
     * роли (по умолчанию BACKLIGHT). В список пока ничего не добавляется и файл не пишется.
     */
    public void onEmptySlotSelected() {
        if (selection.state().isNewSelected()) {
            return;
        }
        AppColor pending = selection.beginNewSlot();
        syncHsvFromColor(pending);
        render();
        setStatus(StatusMessage.info("Выбран новый цвет " + pending.fullLabel() + " " + pending.hex()
                + " — правки пикера меняют будущий слот; ЛКМ по левой половине добавит его в список"));
    }

    /** Клик по правой (серой) половине pending-слота: отмена выбора, выделение сбрасывается в NONE. */
    public void onEmptySlotRightClicked() {
        if (!selection.state().isNewSelected()) {
            return;
        }
        selection.clearPendingSlot();
        syncHsvToTargetIfDiffers();
        render();
        setStatus(StatusMessage.info("Выделение нового цвета отменено — редактируется основной слот «"
                + selection.state().activeMainRole().title() + "»"));
    }

    /**
     * Клик по левой (цветной) половине pending-слота или Enter/Space: pending-цвет добавляется
     * в конец списка обычным цветным слотом (дубликаты разрешены), выделение переходит на него,
     * сохранение выполняется немедленно.
     */
    public void onEmptySlotCommitted() {
        if (!selection.state().isNewSelected()) {
            return;
        }
        AppColor appended = selection.commitPendingSlot();
        if (appended == null) {
            return;
        }
        syncHsvFromColor(appended);
        render();
        int total = selection.state().getSelectedColors().size();
        persistNow("Новый цвет " + appended.fullLabel() + " " + appended.hex()
                + " добавлен и выделен (позиция " + total + " из "
                + selection.state().cycleLength() + ")");
    }

    /** Изменение цвета в пикере (SV-канвас / полоса Hue): меняет текущий выбранный слот. */
    public void onPickerColorChanged(AppColor rawColor, float hueDeg, float saturationPercent, float valuePercent) {
        if (rawColor == null) {
            return;
        }
        hsv = new HsvColor(clamp(hueDeg, 0f, 360f),
                clamp(saturationPercent, 0f, 100f) / 100f,
                clamp(valuePercent, 0f, 100f) / 100f);
        ColorSelectionService.SlotEdit change = selection.editSelectedSlot(rawColor);
        render();
        if (change.changed()) {
            if (change.target() == ColorSelectionService.EditTarget.PENDING) {
                setStatus(StatusMessage.info(actionMessage(change) + " — новый цвет ещё не добавлен в список"));
            } else {
                persistNow(actionMessage(change));
            }
        }
    }

    /** Ввод HEX-поля: распознавание палитры; при ошибке — предупреждение и прежний цвет. */
    public void onHexSubmitted(String text) {
        AppColor parsed = paletteService.fromHex(text);
        if (parsed == null) {
            render();
            setStatus(StatusMessage.warn("HEX должен быть вида #RRGGBB — оставлено прежнее значение "
                    + selection.editTargetColor().hex()));
            return;
        }
        applyExternalColor(parsed);
    }

    /** Ввод полей R/G/B с зажимом 0..255 и возвратом к прежнему значению при ошибке ввода. */
    public void onRgbSubmitted(String rText, String gText, String bText) {
        AppColor cur = selection.editTargetColor();
        int r = ColorInputParser.readClamped(rText, cur.r, 0, 255);
        int g = ColorInputParser.readClamped(gText, cur.g, 0, 255);
        int b = ColorInputParser.readClamped(bText, cur.b, 0, 255);
        applyExternalColor(AppColor.rgb(r, g, b));
    }

    /** Ввод полей H/S/V с зажимом H 0..360, S/V 0..100; HSV сохраняется как введён. */
    public void onHsvSubmitted(String hText, String sText, String vText) {
        int fallbackH = Math.round(hsv.hue());
        int fallbackS = Math.round(hsv.saturation() * 100f);
        int fallbackV = Math.round(hsv.value() * 100f);
        int h = ColorInputParser.readClamped(hText, fallbackH, 0, 360);
        int s = ColorInputParser.readClamped(sText, fallbackS, 0, 100);
        int v = ColorInputParser.readClamped(vText, fallbackV, 0, 100);
        if (h == Math.round(hsv.hue()) && s == Math.round(hsv.saturation() * 100f)
                && v == Math.round(hsv.value() * 100f)) {
            return;
        }
        HsvColor entered = new HsvColor(h, s / 100f, v / 100f);
        int[] rgb = HsvColor.hsvToRgb(h, s / 100f, v / 100f);
        hsv = entered;
        ColorSelectionService.SlotEdit change = selection.editSelectedSlot(AppColor.rgb(rgb[0], rgb[1], rgb[2]));
        render();
        if (change.changed()) {
            if (change.target() == ColorSelectionService.EditTarget.PENDING) {
                setStatus(StatusMessage.info(actionMessage(change) + " — новый цвет ещё не добавлен в список"));
            } else {
                persistNow(actionMessage(change));
            }
        }
    }

    /**
     * Кнопка «Добавить в список»: добавляет цвет активной основной роли в конец; дубль → beep +
     * предупреждение; pending сбрасывается.
     */
    public void onAddCurrentClicked() {
        ColorState st = selection.state();
        MainColorRole role = st.activeMainRole();
        AppColor c = st.getMainColor(role);
        ColorSelectionService.AddResult result = selection.addCurrentToSelected();
        syncHsvToTargetIfDiffers();
        if (!result.added()) {
            if (view != null) {
                view.beep();
            }
            render();
            setStatus(StatusMessage.warn("Цвет " + c.fullLabel() + " " + c.hex() + " уже есть в списке (позиция "
                    + (result.duplicateIndex() + 1) + ") — дубль не добавлен"));
            return;
        }
        render();
        persistNow("Цвет " + c.fullLabel() + " " + c.hex() + " (роль «" + role.title()
                + "») добавлен в список (позиция " + result.position() + " из "
                + selection.state().cycleLength() + ")");
    }

    /** Перемещение свотча (direction −1 вверх, +1 вниз); выделение следует за элементом, pending сбрасывается. */
    public void onMoveSwatch(int index, int direction) {
        ColorSelectionService.MoveResult result = selection.moveSelected(index, direction);
        if (!result.moved()) {
            return;
        }
        syncHsvToTargetIfDiffers();
        render();
        AppColor c = result.color();
        persistNow("Цвет " + c.fullLabel() + " " + c.hex() + " перемещён на позицию "
                + (result.targetIndex() + 1) + " в цикле");
    }

    /** Удаление свотча; выделение удалённого сбрасывается, основные цвета не меняются. */
    public void onRemoveSwatch(int index) {
        AppColor removed = selection.removeSelected(index);
        if (removed == null) {
            return;
        }
        int remaining = selection.state().getSelectedColors().size();
        syncHsvToTargetIfDiffers();
        render();
        persistNow("Цвет " + removed.fullLabel() + " " + removed.hex() + " удалён из списка · осталось "
                + remaining + " " + RussianPlural.colorsWord(remaining));
    }

    /** Кнопка «Очистить список»: очищает список выбранных цветов, роли сохраняются, pending сбрасывается. */
    public void onClearClicked() {
        boolean hadPending = selection.state().isNewSelected();
        boolean cleared = selection.clearSelected();
        if (!cleared) {
            if (hadPending) {
                syncHsvToTargetIfDiffers();
                render();
                setStatus(StatusMessage.info("Выделение нового цвета снято — редактируется основной слот «"
                        + selection.state().activeMainRole().title() + "»"));
            }
            return;
        }
        syncHsvToTargetIfDiffers();
        render();
        persistNow("Список выбранных цветов очищен — резервный цвет роли «"
                + MainColorRole.BACKLIGHT.title() + "» как один цвет цикла");
    }

    // ------------------------------------------------------------- внутреннее

    private void applyExternalColor(AppColor rawColor) {
        ColorSelectionService.SlotEdit change = selection.editSelectedSlot(rawColor);
        if (change.changed()) {
            syncHsvFromColor(change.color());
        }
        render();
        if (change.changed()) {
            if (change.target() == ColorSelectionService.EditTarget.PENDING) {
                setStatus(StatusMessage.info(actionMessage(change) + " — новый цвет ещё не добавлен в список"));
            } else {
                persistNow(actionMessage(change));
            }
        }
    }

    /** Текст действия для статуса: роль основного слота, позиция списка или pending-новый цвет. */
    private static String actionMessage(ColorSelectionService.SlotEdit edit) {
        String prefix;
        if (edit.target() == ColorSelectionService.EditTarget.PENDING) {
            prefix = "Новый цвет: ";
        } else if (edit.target() == ColorSelectionService.EditTarget.SELECTED && edit.slotIndex() >= 0) {
            prefix = "Цвет позиции " + (edit.slotIndex() + 1) + ": ";
        } else if (edit.target() == ColorSelectionService.EditTarget.MAIN && edit.mainRole() != null) {
            prefix = edit.mainRole().title() + ": ";
        } else {
            prefix = "Текущий цвет: ";
        }
        return prefix + edit.color().fullLabel() + " " + edit.color().hex();
    }

    /** Синхронизация HSV с новым редактируемым слотом без потери оттенка для серых цветов. */
    private void syncHsvToTargetIfDiffers() {
        AppColor target = selection.editTargetColor();
        int[] rgb = HsvColor.hsvToRgb(hsv.hue(), hsv.saturation(), hsv.value());
        if (rgb[0] != target.r || rgb[1] != target.g || rgb[2] != target.b) {
            syncHsvFromColor(target);
        }
    }

    private void syncHsvFromColor(AppColor c) {
        float[] raw = HsvColor.rgbToHsv(c.r, c.g, c.b);
        float newHue = (raw[1] > 1e-5f && raw[2] > 1e-5f) ? raw[0] : hsv.hue();
        hsv = new HsvColor(newHue, raw[1], raw[2]);
    }

    /** Немедленная синхронная запись состояния через сервис/порт репозитория. */
    private void persistNow(String actionMessage) {
        try {
            selection.save();
            String location = selection.locationDescription();
            String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            ColorState st = selection.state();
            int m = st.cycleLength();
            String base = "Сохранено: " + location + " · " + time + " · " + m + " "
                    + RussianPlural.colorsWord(m) + " цикла · 44 окна"
                    + (st.isFallback() ? " (резерв: роль «" + MainColorRole.BACKLIGHT.title() + "»)" : "");
            setStatus(StatusMessage.ok(actionMessage == null || actionMessage.isEmpty()
                    ? base : base + " · " + actionMessage));
        } catch (StorageException ex) {
            String err = "Ошибка сохранения " + selection.locationDescription() + ": " + ex.getMessage();
            setStatus(StatusMessage.warn(actionMessage == null || actionMessage.isEmpty()
                    ? err : err + " · " + actionMessage));
        }
    }

    private StatusMessage initialStatus() {
        if (loadResult != null && loadResult.errorMessage() != null) {
            return StatusMessage.warn(loadResult.errorMessage());
        }
        ColorState st = selection.state();
        String location = selection.locationDescription();
        if (loadResult != null && loadResult.loadedExisting()) {
            AppColor backlight = st.getMainColor(MainColorRole.BACKLIGHT);
            int m = st.cycleLength();
            return StatusMessage.info("Загружено при старте: " + location + " · "
                    + MainColorRole.BACKLIGHT.title() + ": " + backlight.fullLabel()
                    + " " + backlight.hex() + " · цикл: " + m + " " + RussianPlural.colorsWord(m)
                    + (st.isFallback() ? " (резерв: роль «" + MainColorRole.BACKLIGHT.title() + "»)" : ""));
        }
        return StatusMessage.info("Файл будет создан при первом изменении: " + location);
    }

    private ColorPickerViewModel buildViewModel() {
        ColorState st = selection.state();
        List<AppColor> selected = st.getSelectedColors();
        List<Assignment.Entry> entries = assignmentService.assignment(st);
        List<ColorPickerViewModel.MainColorView> ordered = new ArrayList<>(MainColorRole.COUNT);
        for (MainColorRole role : MainColorRole.values()) {
            ordered.add(new ColorPickerViewModel.MainColorView(
                    role, st.getMainColor(role), st.isMainSelected(role)));
        }
        return new ColorPickerViewModel(
                ordered,
                st.activeMainRole(),
                selection.editTargetColor(),
                selected,
                st.isMainSelected(),
                st.smallSelectedIndex(),
                hsv,
                st.isFallback(),
                st.cycleLength(),
                entries,
                paletteService.all(),
                selection.locationDescription(),
                !selected.isEmpty(),
                st.isNewSelected(),
                st.isNewSelected() ? st.pendingColor() : null,
                highlightService.state(new HighlightPolicy.Context(
                        selection.editTargetColor(), st, paletteService.all(), entries)));
    }

    private void render() {
        viewModel = buildViewModel();
        if (view != null) {
            view.render(viewModel);
        }
    }

    private void setStatus(StatusMessage message) {
        this.status = message;
        if (view != null) {
            view.showStatus(message);
        }
    }

    private static float clamp(float v, float min, float max) {
        return v < min ? min : (v > max ? max : v);
    }
}
