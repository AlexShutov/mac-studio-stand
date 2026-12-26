package ru.macstudio.colorpicker.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Агрегат состояния выбора: пять основных цветов по ролям {@link MainColorRole},
 * упорядоченный список цветов цикла, взаимоисключающее выделение свотчей
 * ({@link SwatchSelection}: NONE/MAIN(role)/SMALL/NEW) и временный pending-цвет
 * нового слота (не сериализуется, живёт до коммита/отмены).
 *
 * Активная основная роль (цель правки в состоянии NONE/MAIN и источник pending/добавления)
 * по умолчанию — {@link MainColorRole#BACKLIGHT}; выбор MAIN(role) запоминает её как последнюю
 * выбранную, переход в SMALL/NEW и отмена в NONE возвращают правку к этой последней роли.
 */
public final class ColorState {
    private final EnumMap<MainColorRole, AppColor> mainColors = new EnumMap<>(MainColorRole.class);
    private MainColorRole activeMainRole = MainColorRole.DEFAULT;
    private final List<AppColor> selected = new ArrayList<>();
    private final SwatchSelection selection = new SwatchSelection();
    private AppColor pendingColor;

    /** Совместимый конструктор: все 5 ролей получают один и тот же начальный цвет. */
    public ColorState(AppColor initial) {
        if (initial == null) {
            throw new IllegalArgumentException("Основной цвет не задан");
        }
        for (MainColorRole role : MainColorRole.values()) {
            mainColors.put(role, initial);
        }
    }

    /**
     * Конструктор из карты ролей. Отсутствующие роли добираются из цвета BACKLIGHT,
     * а если его нет — из первого заданного цвета карты.
     */
    public ColorState(Map<MainColorRole, AppColor> initial) {
        if (initial == null) {
            throw new IllegalArgumentException("Карта основных цветов не задана");
        }
        AppColor base = initial.get(MainColorRole.DEFAULT);
        if (base == null) {
            for (MainColorRole role : MainColorRole.values()) {
                if (initial.get(role) != null) {
                    base = initial.get(role);
                    break;
                }
            }
        }
        if (base == null) {
            throw new IllegalArgumentException("Нет ни одного основного цвета");
        }
        for (MainColorRole role : MainColorRole.values()) {
            AppColor c = initial.get(role);
            mainColors.put(role, c != null ? c : base);
        }
    }

    /** Неизменяемая карта всех 5 основных цветов в порядке ролей. */
    public Map<MainColorRole, AppColor> getMainColors() {
        return Collections.unmodifiableMap(new EnumMap<>(mainColors));
    }

    public AppColor getMainColor(MainColorRole role) {
        if (role == null) {
            throw new IllegalArgumentException("Роль основного цвета не задана");
        }
        return mainColors.get(role);
    }

    /** Меняет только цвет указанной роли; остальные роли, список и выделение не меняются. */
    public void setMainColor(MainColorRole role, AppColor color) {
        if (role == null) {
            throw new IllegalArgumentException("Роль основного цвета не задана");
        }
        if (color != null) {
            this.mainColors.put(role, color);
        }
    }

    /** Совместимый доступ: цвет активной основной роли (по умолчанию BACKLIGHT). */
    public AppColor getMainColor() {
        return getMainColor(activeMainRole);
    }

    /** Совместимая правка: меняет цвет активной основной роли. */
    public void setMainColor(AppColor color) {
        setMainColor(activeMainRole, color);
    }

    /** Активная основная роль — цель правки в NONE/MAIN и источник pending/добавления. */
    public MainColorRole activeMainRole() {
        return activeMainRole;
    }

    /** Роль выделенного основного слота (MAIN); null для NONE/SMALL/NEW. */
    public MainColorRole selectedMainRole() {
        return selection.mainRole();
    }

    public List<AppColor> getSelectedColors() {
        return Collections.unmodifiableList(selected);
    }

    public int indexOfRgb(int r, int g, int b) {
        for (int i = 0; i < selected.size(); i++) {
            AppColor c = selected.get(i);
            if (c.r == r && c.g == g && c.b == b) {
                return i;
            }
        }
        return -1;
    }

    /** Добавляет цвет в конец цикла; при точном RGB-дубле возвращает false. Выделение не появляется само. */
    public boolean addSelected(AppColor color) {
        clearPending();
        if (color == null || indexOfRgb(color.r, color.g, color.b) >= 0) {
            return false;
        }
        selected.add(color);
        selection.onListSizeChanged(selected.size());
        return true;
    }

    /** Заменяет цвет по индексу (дубли разрешены). Правки основных цветов в пикере список не меняют. */
    public void setSelected(int index, AppColor color) {
        if (index < 0 || index >= selected.size()) {
            throw new IndexOutOfBoundsException("Нет цвета с позицией " + index);
        }
        if (color != null) {
            selected.set(index, color);
        }
    }

    /** Индекс активного свотча при загрузке: совпадающий с цветом BACKLIGHT, иначе 0; -1 для пустого списка. */
    public int activeIndexForMain() {
        if (selected.isEmpty()) {
            return -1;
        }
        AppColor backlight = getMainColor(MainColorRole.BACKLIGHT);
        int idx = indexOfRgb(backlight.r, backlight.g, backlight.b);
        return idx >= 0 ? idx : 0;
    }

    /** Удаляет элемент; выделение удалённого сбрасывается, следующие сдвигаются, pending сбрасывается. */
    public AppColor removeSelected(int index) {
        if (index < 0 || index >= selected.size()) {
            throw new IndexOutOfBoundsException("Нет цвета с позицией " + index);
        }
        clearPending();
        AppColor removed = selected.remove(index);
        selection.onRemove(index);
        selection.onListSizeChanged(selected.size());
        return removed;
    }

    /** Меняет местами элемент с предыдущим; выделение следует за тем же элементом, pending сбрасывается. */
    public boolean moveUp(int index) {
        if (index <= 0 || index >= selected.size()) {
            return false;
        }
        clearPending();
        Collections.swap(selected, index, index - 1);
        selection.onMove(index, index - 1);
        return true;
    }

    /** Меняет местами элемент со следующим; выделение следует за тем же элементом, pending сбрасывается. */
    public boolean moveDown(int index) {
        if (index < 0 || index >= selected.size() - 1) {
            return false;
        }
        clearPending();
        Collections.swap(selected, index, index + 1);
        selection.onMove(index, index + 1);
        return true;
    }

    /** Очищает список; выделение маленького свотча и pending сбрасываются, основные цвета сохраняются. */
    public void clearSelected() {
        clearPending();
        selected.clear();
        selection.onClear();
        selection.onListSizeChanged(0);
    }

    /** Заменяет список выбранных цветов, сохраняя порядок и отбрасывая дубли; pending сбрасывается. */
    public void replaceSelected(List<AppColor> colors) {
        clearPending();
        selected.clear();
        if (colors != null) {
            for (AppColor c : colors) {
                if (c == null || indexOfRgb(c.r, c.g, c.b) >= 0) {
                    continue;
                }
                selected.add(c);
            }
        }
        selection.onListSizeChanged(selected.size());
    }

    public boolean isFallback() {
        return selected.isEmpty();
    }

    public int cycleLength() {
        return selected.isEmpty() ? 1 : selected.size();
    }

    /** Назначение окон 1–44; в резервном режиме все окна получают цвет роли BACKLIGHT. */
    public List<Assignment.Entry> assignment() {
        return Assignment.assign(selected, getMainColor(MainColorRole.BACKLIGHT));
    }

    // ------------------------------------------------------------- выделение и pending

    public SwatchSelection.Kind selectionKind() {
        return selection.kind();
    }

    public boolean isMainSelected() {
        return selection.isMainSelected();
    }

    public boolean isMainSelected(MainColorRole role) {
        return selection.isMainSelected(role);
    }

    /** Выбран последний пустой слот как pending-новый цвет (ещё не в списке). */
    public boolean isNewSelected() {
        return selection.isNewSelected();
    }

    /** Pending-цвет нового слота; null, если пустой слот не выбран. Не сериализуется. */
    public AppColor pendingColor() {
        return selection.isNewSelected() ? pendingColor : null;
    }

    public int smallSelectedIndex() {
        return selection.smallIndex();
    }

    public boolean isSmallSelected(int index) {
        return selection.isSmallSelected(index);
    }

    /** Выбирает основной слот роли; она становится активной и запоминается как последняя выбранная. */
    public void selectMain(MainColorRole role) {
        MainColorRole chosen = role == null ? MainColorRole.DEFAULT : role;
        clearPending();
        activeMainRole = chosen;
        selection.selectMain(chosen);
    }

    /** Совместимый выбор основного слота без роли: активная (последняя выбранная, по умолчанию BACKLIGHT) роль. */
    public void selectMain() {
        selectMain(activeMainRole);
    }

    /** Выделяет элемент списка; активная основная роль запоминается для возврата в NONE/MAIN. */
    public void selectSmall(int index) {
        clearPending();
        selection.selectSmall(index);
    }

    /**
     * Клик по пустому последнему слоту в покое: выделение NEW, начальный pending-цвет —
     * предыдущий элемент последовательности (последний выбранный цвет), а если список пуст —
     * цвет текущей активной основной роли (по умолчанию BACKLIGHT). Список и цвета не меняются.
     */
    public AppColor beginNewSlot() {
        pendingColor = selected.isEmpty() ? getMainColor(activeMainRole) : selected.get(selected.size() - 1);
        selection.selectNew();
        return pendingColor;
    }

    /** Правка pending-цвета нового слота (до коммита); список и основные цвета не меняются. */
    public void setPendingColor(AppColor color) {
        if (color != null && selection.isNewSelected()) {
            pendingColor = color;
        }
    }

    /** Сбрасывает pending и выделение NEW (если оно было); выделение MAIN/SMALL не трогает. */
    public void clearPending() {
        pendingColor = null;
        if (selection.isNewSelected()) {
            selection.clear();
        }
    }

    /**
     * Коммит нового слота: pending-цвет добавляется в конец списка как обычный элемент
     * (дубликаты разрешены), выделение переходит на последний добавленный слот SMALL.
     */
    public AppColor commitPending() {
        if (!selection.isNewSelected() || pendingColor == null) {
            return null;
        }
        AppColor appended = pendingColor;
        selected.add(appended);
        selection.onListSizeChanged(selected.size());
        selection.selectSmall(selected.size() - 1);
        pendingColor = null;
        return appended;
    }

    public void clearSelection() {
        clearPending();
        selection.clear();
    }
}
