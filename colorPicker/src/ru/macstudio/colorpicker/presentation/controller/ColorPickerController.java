package ru.macstudio.colorpicker.presentation.controller;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.HsvColor;
import ru.macstudio.colorpicker.domain.service.AssignmentService;
import ru.macstudio.colorpicker.domain.service.ColorSelectionService;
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

    private ColorPickerView view;
    private ColorPickerViewModel viewModel;
    private StatusMessage status;
    private HsvColor hsv;

    public ColorPickerController(ColorSelectionService selection, PaletteService paletteService,
                                 AssignmentService assignmentService, ColorSelectionService.LoadResult loadResult) {
        if (selection == null) {
            throw new IllegalArgumentException("Сервис выбора не задан");
        }
        if (paletteService == null) {
            throw new IllegalArgumentException("Сервис палитры не задан");
        }
        if (assignmentService == null) {
            throw new IllegalArgumentException("Сервис назначения не задан");
        }
        this.selection = selection;
        this.paletteService = paletteService;
        this.assignmentService = assignmentService;
        this.loadResult = loadResult;
        ColorState st = selection.state();
        this.hsv = HsvColor.fromRgb(st.getMainColor().r, st.getMainColor().g, st.getMainColor().b);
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

    /** Клик по свотчу палитры проекта: копирует пресет в основной цвет, выделение → NONE. */
    public void onPaletteSwatchClicked(AppColor preset) {
        if (preset == null) {
            return;
        }
        AppColor picked = selection.copyPalettePreset(preset.r, preset.g, preset.b);
        syncHsvFromColor(picked);
        render();
        persistNow("Текущий цвет: " + picked.fullLabel() + " " + picked.hex() + " · из палитры проекта");
    }

    /** Клик по большому свотчу: выделение MAIN; цвет не меняется. */
    public void onBigSwatchClicked() {
        selection.selectMain();
        syncHsvFromColor(selection.editTargetColor());
        render();
        setStatus(StatusMessage.info("Выделен основной цвет — правки пикера меняют его"));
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

    /** Клик по пустому последнему слоту: добавляет основной цвет в конец и выделяет новый слот. */
    public void onEmptySlotClicked() {
        AppColor c = selection.state().getMainColor();
        ColorSelectionService.AddResult result = selection.addNewSlotFromMain();
        if (!result.added()) {
            if (view != null) {
                view.beep();
            }
            render();
            setStatus(StatusMessage.warn("Цвет " + c.fullLabel() + " " + c.hex() + " уже есть в списке (позиция "
                    + (result.duplicateIndex() + 1) + ") — дубль не добавлен"));
            return;
        }
        syncHsvFromColor(c);
        render();
        persistNow("Новый цвет " + c.fullLabel() + " " + c.hex() + " добавлен и выделен (позиция "
                + result.position() + " из " + selection.state().cycleLength() + ")");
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
            persistNow(actionMessage(change));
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
        HsvColor entered = new HsvColor(h, s / 100f, v / 100f);
        int[] rgb = HsvColor.hsvToRgb(h, s / 100f, v / 100f);
        hsv = entered;
        ColorSelectionService.SlotEdit change = selection.editSelectedSlot(AppColor.rgb(rgb[0], rgb[1], rgb[2]));
        render();
        if (change.changed()) {
            persistNow(actionMessage(change));
        }
    }

    /** Кнопка «Добавить в список»: добавляет текущий основной цвет в конец; дубль → beep + предупреждение. */
    public void onAddCurrentClicked() {
        AppColor c = selection.state().getMainColor();
        ColorSelectionService.AddResult result = selection.addCurrentToSelected();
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
        persistNow("Цвет " + c.fullLabel() + " " + c.hex() + " добавлен в список (позиция "
                + result.position() + " из " + selection.state().cycleLength() + ")");
    }

    /** Перемещение свотча (direction −1 вверх, +1 вниз); выделение следует за элементом. */
    public void onMoveSwatch(int index, int direction) {
        ColorSelectionService.MoveResult result = selection.moveSelected(index, direction);
        if (!result.moved()) {
            return;
        }
        render();
        AppColor c = result.color();
        persistNow("Цвет " + c.fullLabel() + " " + c.hex() + " перемещён на позицию "
                + (result.targetIndex() + 1) + " в цикле");
    }

    /** Удаление свотча; выделение удалённого сбрасывается, основной цвет не меняется. */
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

    /** Кнопка «Очистить список»: очищает список выбранных цветов, основной цвет сохраняется. */
    public void onClearClicked() {
        if (!selection.clearSelected()) {
            return;
        }
        syncHsvToTargetIfDiffers();
        render();
        persistNow("Список выбранных цветов очищен — используется текущий цвет как один цвет цикла");
    }

    // ------------------------------------------------------------- внутреннее

    private void applyExternalColor(AppColor rawColor) {
        ColorSelectionService.SlotEdit change = selection.editSelectedSlot(rawColor);
        if (change.changed()) {
            syncHsvFromColor(change.color());
        }
        render();
        if (change.changed()) {
            persistNow(actionMessage(change));
        }
    }

    /** Текст действия для статуса: основной слот или конкретная позиция списка. */
    private static String actionMessage(ColorSelectionService.SlotEdit edit) {
        String prefix = edit.slotIndex() >= 0 ? "Цвет позиции " + (edit.slotIndex() + 1) + ": " : "Текущий цвет: ";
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
                    + (st.isFallback() ? " (резервный текущий цвет)" : "");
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
            AppColor main = st.getMainColor();
            int m = st.cycleLength();
            return StatusMessage.info("Загружено при старте: " + location + " · текущий " + main.fullLabel()
                    + " " + main.hex() + " · цикл: " + m + " " + RussianPlural.colorsWord(m)
                    + (st.isFallback() ? " (резервный текущий цвет)" : ""));
        }
        return StatusMessage.info("Файл будет создан при первом изменении: " + location);
    }

    private ColorPickerViewModel buildViewModel() {
        ColorState st = selection.state();
        List<AppColor> selected = st.getSelectedColors();
        List<Assignment.Entry> entries = assignmentService.assignment(st);
        return new ColorPickerViewModel(
                st.getMainColor(),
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
                !selected.isEmpty());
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
