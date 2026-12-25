package ru.macstudio.colorpicker.domain.service;

import java.util.List;
import java.util.Optional;

import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;

/**
 * Сценарии использования состояния выбора цветов: загрузка/резервный старт,
 * копирование цвета палитры или выбранного свотча в основной, правка основного цвета,
 * добавление/перемещение/удаление/очистка списка и сохранение через порт репозитория.
 * Не содержит Swing и не форматирует тексты интерфейса.
 */
public final class ColorSelectionService {

    public record LoadResult(boolean loadedExisting, String errorMessage) {
    }

    public record ColorChange(AppColor color, boolean changed) {
    }

    /** Правка выбранного слота: slotIndex = -1 для основного цвета, иначе позиция в списке. */
    public record SlotEdit(AppColor color, boolean changed, int slotIndex) {
    }

    public record AddResult(boolean added, int position, int duplicateIndex) {
    }

    public record MoveResult(boolean moved, AppColor color, int targetIndex) {
    }

    private final ColorStateRepository repository;
    private final PaletteService paletteService;
    private ColorState state;

    public ColorSelectionService(ColorStateRepository repository, PaletteService paletteService) {
        if (repository == null) {
            throw new IllegalArgumentException("Репозиторий не задан");
        }
        if (paletteService == null) {
            throw new IllegalArgumentException("Сервис палитры не задан");
        }
        this.repository = repository;
        this.paletteService = paletteService;
    }

    /** Загружает состояние из репозитория; при отсутствии/ошибке — состояние с цветом по умолчанию. */
    public LoadResult loadOrDefault() {
        try {
            Optional<ColorState> loaded = repository.load();
            if (loaded.isPresent()) {
                state = loaded.get();
                return new LoadResult(true, null);
            }
        } catch (StorageException ex) {
            state = new ColorState(paletteService.defaultColor());
            String message = "Не удалось прочитать " + repository.locationDescription() + ": " + ex.getMessage()
                    + " · используется цвет по умолчанию";
            return new LoadResult(false, message);
        }
        state = new ColorState(paletteService.defaultColor());
        return new LoadResult(false, null);
    }

    /** Текущее состояние (после {@link #loadOrDefault()}). */
    public ColorState state() {
        if (state == null) {
            throw new IllegalStateException("Состояние не загружено: вызовите loadOrDefault()");
        }
        return state;
    }

    /** Клик по пресету палитры: копирует пресет в основной цвет и сбрасывает выделение в NONE. */
    public AppColor copyPalettePreset(int r, int g, int b) {
        ColorState st = state();
        AppColor picked = paletteService.resolve(r, g, b);
        st.onPaletteClick();
        st.setMainColor(picked);
        return picked;
    }

    /** Клик по большому свотчу: выделение MAIN (цвет не меняется). */
    public void selectMain() {
        state().selectMain();
    }

    /** Клик по маленькому свотчу: выделяет его для правки в пикере; цвета не меняются. */
    public AppColor selectSmall(int index) {
        ColorState st = state();
        List<AppColor> sel = st.getSelectedColors();
        if (index < 0 || index >= sel.size()) {
            return null;
        }
        st.selectSmall(index);
        return sel.get(index);
    }

    /** Цвет, который сейчас редактируется пикером: выбранный маленький слот или основной при NONE/MAIN. */
    public AppColor editTargetColor() {
        ColorState st = state();
        int idx = st.smallSelectedIndex();
        if (idx >= 0 && idx < st.getSelectedColors().size()) {
            return st.getSelectedColors().get(idx);
        }
        return st.getMainColor();
    }

    /** Индекс редактируемого маленького слота или -1, если редактируется основной цвет. */
    public int editTargetIndex() {
        ColorState st = state();
        int idx = st.smallSelectedIndex();
        return idx >= 0 && idx < st.getSelectedColors().size() ? idx : -1;
    }

    /** Правка основного цвета из пикера/полей: меняет ТОЛЬКО основной цвет (с распознаванием палитры). */
    public ColorChange setMainColor(AppColor rawColor) {
        ColorState st = state();
        if (rawColor == null) {
            return new ColorChange(st.getMainColor(), false);
        }
        AppColor resolved = paletteService.resolve(rawColor.r, rawColor.g, rawColor.b);
        boolean changed = !st.getMainColor().sameRgb(resolved);
        st.setMainColor(resolved);
        return new ColorChange(resolved, changed);
    }

    /**
     * Правка цвета в пикере/полях: меняет ТОЛЬКО текущий выбранный слот — выбранный маленький
     * свотч, либо основной цвет при выделении MAIN/NONE. Остальные цвета и палитра не меняются.
     */
    public SlotEdit editSelectedSlot(AppColor rawColor) {
        ColorState st = state();
        List<AppColor> sel = st.getSelectedColors();
        int idx = st.smallSelectedIndex();
        if (idx < 0 || idx >= sel.size()) {
            idx = -1;
        }
        AppColor current = idx >= 0 ? sel.get(idx) : st.getMainColor();
        if (rawColor == null) {
            return new SlotEdit(current, false, idx);
        }
        AppColor resolved = paletteService.resolve(rawColor.r, rawColor.g, rawColor.b);
        boolean changed = !current.sameRgb(resolved);
        if (idx >= 0) {
            st.setSelected(idx, resolved);
        } else {
            st.setMainColor(resolved);
        }
        return new SlotEdit(resolved, changed, idx);
    }

    /** Добавляет текущий основной цвет в конец списка; точный RGB-дубль отклоняется. */
    public AddResult addCurrentToSelected() {
        return appendMainColor();
    }

    /** Пустой последний слот: добавляет основной цвет в конец и делает новый слот редактируемым. */
    public AddResult addNewSlotFromMain() {
        AddResult result = appendMainColor();
        if (result.added()) {
            state().selectSmall(result.position() - 1);
        }
        return result;
    }

    private AddResult appendMainColor() {
        ColorState st = state();
        AppColor c = st.getMainColor();
        int existing = st.indexOfRgb(c.r, c.g, c.b);
        if (existing >= 0) {
            return new AddResult(false, -1, existing);
        }
        boolean added = st.addSelected(c);
        return new AddResult(added, added ? st.getSelectedColors().size() : -1, -1);
    }

    /** Перемещает элемент списка на соседнюю позицию; выделение следует за элементом. */
    public MoveResult moveSelected(int index, int direction) {
        ColorState st = state();
        List<AppColor> sel = st.getSelectedColors();
        if (index < 0 || index >= sel.size()) {
            return new MoveResult(false, null, index);
        }
        AppColor color = sel.get(index);
        boolean moved = direction < 0 ? st.moveUp(index) : st.moveDown(index);
        if (!moved) {
            return new MoveResult(false, color, index);
        }
        return new MoveResult(true, color, index + direction);
    }

    /** Удаляет элемент списка; выделение удалённого сбрасывается, основной цвет не меняется. */
    public AppColor removeSelected(int index) {
        ColorState st = state();
        if (index < 0 || index >= st.getSelectedColors().size()) {
            return null;
        }
        return st.removeSelected(index);
    }

    /** Очищает список выбранных цветов (если он не пуст); основной цвет сохраняется. */
    public boolean clearSelected() {
        ColorState st = state();
        if (st.isFallback()) {
            return false;
        }
        st.clearSelected();
        return true;
    }

    /** Синхронное сохранение состояния целиком через порт репозитория. */
    public void save() throws StorageException {
        repository.save(state());
    }

    public String locationDescription() {
        return repository.locationDescription();
    }
}
