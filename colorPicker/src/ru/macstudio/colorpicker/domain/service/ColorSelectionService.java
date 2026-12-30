package ru.macstudio.colorpicker.domain.service;

import java.util.List;
import java.util.Optional;

import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.DefaultColorScheme;
import ru.macstudio.colorpicker.domain.model.MainColorRole;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;

/**
 * Сценарии использования состояния выбора цветов: загрузка/резервный старт,
 * выбор основного слота любой из 5 ролей, правка конкретной роли или выбранного слота,
 * добавление/перемещение/удаление/очистка списка и сохранение через порт репозитория.
 * Не содержит Swing и не форматирует тексты интерфейса.
 */
public final class ColorSelectionService {

    public record LoadResult(boolean loadedExisting, String errorMessage) {
    }

    public record ColorChange(AppColor color, boolean changed) {
    }

    /** Какой слот правится: основной (с ролью), элемент списка или pending-новый цвет пустого слота. */
    public enum EditTarget { MAIN, SELECTED, PENDING }

    /** Индекс pending-слота в {@link SlotEdit#slotIndex()} (основной = -1, список >= 0). */
    public static final int PENDING_SLOT_INDEX = -2;

    /**
     * Правка выбранного слота: для MAIN задана роль {@link #mainRole()}, для SELECTED — индекс
     * списка {@link #slotIndex()}, для PENDING — {@link #PENDING_SLOT_INDEX}.
     */
    public record SlotEdit(AppColor color, boolean changed, int slotIndex, EditTarget target,
                           MainColorRole mainRole) {
        public SlotEdit {
            if (target == null) {
                throw new IllegalArgumentException("Цель правки не задана");
            }
            if (target != EditTarget.MAIN) {
                mainRole = null;
            }
        }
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

    /**
     * Загружает состояние из репозитория; при отсутствии/ошибке — состояние схемы цветов
     * по умолчанию (роли и цикл выбранных цветов; если схемы нет — совместимый один цвет).
     * После загрузки выделена активная основная роль (по умолчанию BACKLIGHT); файл не пишется.
     */
    public LoadResult loadOrDefault() {
        try {
            Optional<ColorState> loaded = repository.load();
            if (loaded.isPresent()) {
                state = loaded.get();
                state.selectMain(state.activeMainRole());
                return new LoadResult(true, null);
            }
        } catch (StorageException ex) {
            state = createDefaultState();
            state.selectMain(state.activeMainRole());
            String message = "Не удалось прочитать " + repository.locationDescription() + ": " + ex.getMessage()
                    + " · используется цвет по умолчанию";
            return new LoadResult(false, message);
        }
        state = createDefaultState();
        state.selectMain(state.activeMainRole());
        return new LoadResult(false, null);
    }

    private ColorState createDefaultState() {
        DefaultColorScheme scheme = paletteService.defaultScheme();
        if (scheme != null) {
            return scheme.createState();
        }
        return new ColorState(paletteService.defaultColor());
    }

    /** Текущее состояние (после {@link #loadOrDefault()}). */
    public ColorState state() {
        if (state == null) {
            throw new IllegalStateException("Состояние не загружено: вызовите loadOrDefault()");
        }
        return state;
    }

    /** Клик по основному слоту роли: выделение MAIN(role); роль становится активной целью правки. */
    public AppColor selectMain(MainColorRole role) {
        ColorState st = state();
        st.selectMain(role);
        return st.getMainColor(st.activeMainRole());
    }

    /** Совместимый вход без роли: выделяет активную основную роль (по умолчанию BACKLIGHT). */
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

    /** Активная основная роль состояния (последняя выбранная, по умолчанию BACKLIGHT). */
    public MainColorRole activeMainRole() {
        return state().activeMainRole();
    }

    /**
     * Цвет, который сейчас редактируется пикером: pending-новый цвет при выделении NEW,
     * выбранный маленький слот при SMALL, иначе цвет активной основной роли (NONE/MAIN).
     */
    public AppColor editTargetColor() {
        ColorState st = state();
        if (st.isNewSelected()) {
            AppColor pending = st.pendingColor();
            if (pending != null) {
                return pending;
            }
        }
        int idx = st.smallSelectedIndex();
        if (idx >= 0 && idx < st.getSelectedColors().size()) {
            return st.getSelectedColors().get(idx);
        }
        return st.getMainColor(st.activeMainRole());
    }

    /**
     * Индекс редактируемого слота: -1 основной слот роли, >= 0 позиция списка,
     * {@link #PENDING_SLOT_INDEX} (-2) для pending-нового цвета пустого слота.
     */
    public int editTargetIndex() {
        ColorState st = state();
        if (st.isNewSelected()) {
            return PENDING_SLOT_INDEX;
        }
        int idx = st.smallSelectedIndex();
        return idx >= 0 && idx < st.getSelectedColors().size() ? idx : -1;
    }

    /** Правка основного цвета конкретной роли (с распознаванием палитры); остальные роли не меняются. */
    public ColorChange setMainColor(MainColorRole role, AppColor rawColor) {
        if (role == null) {
            throw new IllegalArgumentException("Роль основного цвета не задана");
        }
        ColorState st = state();
        AppColor current = st.getMainColor(role);
        if (rawColor == null) {
            return new ColorChange(current, false);
        }
        AppColor resolved = paletteService.resolve(rawColor.r, rawColor.g, rawColor.b);
        boolean changed = !current.sameRgb(resolved);
        st.setMainColor(role, resolved);
        return new ColorChange(resolved, changed);
    }

    /** Совместимая правка основного цвета: меняет активную основную роль. */
    public ColorChange setMainColor(AppColor rawColor) {
        return setMainColor(state().activeMainRole(), rawColor);
    }

    /**
     * Правка цвета в пикере/полях: меняет ТОЛЬКО текущий выбранный слот — pending-новый цвет
     * при выделении NEW, выбранный маленький свотч при SMALL, либо цвет активной основной роли
     * при MAIN/NONE. Остальные основные роли, список и палитра не меняются.
     */
    public SlotEdit editSelectedSlot(AppColor rawColor) {
        ColorState st = state();
        if (st.isNewSelected()) {
            AppColor current = st.pendingColor();
            if (current == null) {
                current = st.getMainColor(st.activeMainRole());
            }
            if (rawColor == null) {
                return new SlotEdit(current, false, PENDING_SLOT_INDEX, EditTarget.PENDING, null);
            }
            AppColor resolved = paletteService.resolve(rawColor.r, rawColor.g, rawColor.b);
            boolean changed = !current.sameRgb(resolved);
            if (changed) {
                st.setPendingColor(resolved);
            }
            return new SlotEdit(resolved, changed, PENDING_SLOT_INDEX, EditTarget.PENDING, null);
        }
        List<AppColor> sel = st.getSelectedColors();
        int idx = st.smallSelectedIndex();
        if (idx >= 0 && idx < sel.size()) {
            AppColor current = sel.get(idx);
            if (rawColor == null) {
                return new SlotEdit(current, false, idx, EditTarget.SELECTED, null);
            }
            AppColor resolved = paletteService.resolve(rawColor.r, rawColor.g, rawColor.b);
            boolean changed = !current.sameRgb(resolved);
            if (changed) {
                st.setSelected(idx, resolved);
            }
            return new SlotEdit(resolved, changed, idx, EditTarget.SELECTED, null);
        }
        MainColorRole role = st.activeMainRole();
        AppColor current = st.getMainColor(role);
        if (rawColor == null) {
            return new SlotEdit(current, false, -1, EditTarget.MAIN, role);
        }
        AppColor resolved = paletteService.resolve(rawColor.r, rawColor.g, rawColor.b);
        boolean changed = !current.sameRgb(resolved);
        if (changed) {
            st.setMainColor(role, resolved);
        }
        return new SlotEdit(resolved, changed, -1, EditTarget.MAIN, role);
    }

    /** Клик по пустому последнему слоту в покое: выбирает pending-новый цвет без добавления в список. */
    public AppColor beginNewSlot() {
        return state().beginNewSlot();
    }

    /** Отмена pending-нового цвета (правая половина пустого слота или Esc): выделение → NONE. */
    public void clearPendingSlot() {
        state().clearPending();
    }

    /**
     * Коммит pending-нового цвета (левая половина пустого слота/Enter): добавляет его в конец
     * списка как обычный элемент (дубликаты разрешены) и выделяет последний слот SMALL.
     * Возвращает добавленный цвет или null, если pending не выбран.
     */
    public AppColor commitPendingSlot() {
        return state().commitPending();
    }

    /**
     * Добавляет цвет активной основной роли в конец списка (не выбранный второстепенный слот);
     * точный RGB-дубль отклоняется; pending сбрасывается.
     */
    public AddResult addCurrentToSelected() {
        state().clearPending();
        return appendActiveMainColor();
    }

    private AddResult appendActiveMainColor() {
        ColorState st = state();
        AppColor c = st.getMainColor(st.activeMainRole());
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

    /** Удаляет элемент списка; выделение удалённого сбрасывается, основные цвета не меняются. */
    public AppColor removeSelected(int index) {
        ColorState st = state();
        if (index < 0 || index >= st.getSelectedColors().size()) {
            return null;
        }
        return st.removeSelected(index);
    }

    /** Очищает список выбранных цветов (если он не пуст); основные цвета сохраняются, pending сбрасывается. */
    public boolean clearSelected() {
        ColorState st = state();
        st.clearPending();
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
