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

    /**
     * Цель клика по 3D: MAIN — править основную роль (знак или BACKLIGHT для свечения/щели/корпуса/ленты/стола),
     * SMALL — править цвет списка с индексом colorIndex, NONE — выбор не менять.
     */
    public record ClickTarget(Kind kind, MainColorRole role, int colorIndex) {
    }

    /** Результат клика по 3D: исходный id части (0 — фон, 1 — корпус) и цель выбора цвета. */
    public record Pick(int id, ClickTarget target) {
    }

    /** Номер окна 1..44 для id части 2..45, иначе −1. */
    public static int windowNumber(int id) {
        if (id >= StandGeometry.ID_WINDOW_FIRST && id <= StandGeometry.ID_WINDOW_LAST) {
            return id - StandGeometry.ID_WINDOW_FIRST + 1;
        }
        return -1;
    }

    /**
     * 64 цвета ARGB по id части (0 = нет своего цвета): [2..45] окна, [46..49] знаки,
     * [60] цвет нижней подсветки (роль BACKLIGHT).
     */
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
        ColorPickerViewModel.MainColorView backlight = vm.mainView(MainColorRole.BACKLIGHT);
        if (backlight != null) {
            colors[StandGeometry.ID_BACKLIGHT] = argb(backlight.color());
        }
        return colors;
    }

    /**
     * Что править после клика по части id: окна 2..45 — SMALL (или MAIN BACKLIGHT в резервном цикле),
     * знаки 46..49 — MAIN(роль знака), свечение/щель/корпус/металл/ножки/подложки/лента/стол
     * (1, 50, 51, 52..55, 60, 62, 63) — MAIN BACKLIGHT; фон 0 и неизвестные id — NONE (фон не меняет
     * выбор и подсветку).
     */
    public static ClickTarget clickTarget(int id, ColorPickerViewModel vm) {
        if (vm == null) {
            return new ClickTarget(Kind.NONE, null, -1);
        }
        if (id >= StandGeometry.ID_WINDOW_FIRST && id <= StandGeometry.ID_WINDOW_LAST) {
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
        if (id >= StandGeometry.ID_SIGN_FIRST && id <= StandGeometry.ID_SIGN_LAST) {
            return new ClickTarget(Kind.MAIN, StandGeometry.signRole(id), -1);
        }
        if (id == StandGeometry.ID_BODY || id == StandGeometry.ID_METAL || id == StandGeometry.ID_FOOT
                || (id >= StandGeometry.ID_BACKING_FIRST && id <= StandGeometry.ID_BACKING_LAST)
                || id == StandGeometry.ID_BACKLIGHT || id == StandGeometry.ID_RIBBON
                || id == StandGeometry.ID_TABLE) {
            return new ClickTarget(Kind.MAIN, MainColorRole.BACKLIGHT, -1);
        }
        return new ClickTarget(Kind.NONE, null, -1);
    }

    /** Радиус поиска ближайшего знака вокруг клика в пикселях физического буфера: 8..24, ~min(w,h)/50. */
    public static int signPickRadius(int width, int height) {
        int m = Math.min(Math.max(1, width), Math.max(1, height));
        return Math.max(8, Math.min(24, m / 50));
    }

    /**
     * Id знака для клика: окна 2..45 и центральный знак 46..49 имеют приоритет; иначе ищется
     * ближайший знак 46..49 в патче width×height в пределах radius (dx²+dy² ≤ radius²),
     * при равном расстоянии — меньший id; если знак не найден или патч/координаты некорректны —
     * возвращается centerId.
     */
    public static int nearbySignId(int centerId, int[] ids, int width, int height,
                                   int centerX, int centerY, int radius) {
        if (ids == null || width <= 0 || height <= 0 || radius < 0
                || centerX < 0 || centerX >= width || centerY < 0 || centerY >= height
                || ids.length < (long) width * height) {
            return centerId;
        }
        if (centerId >= StandGeometry.ID_WINDOW_FIRST && centerId <= StandGeometry.ID_WINDOW_LAST) {
            return centerId;
        }
        if (centerId >= StandGeometry.ID_SIGN_FIRST && centerId <= StandGeometry.ID_SIGN_LAST) {
            return centerId;
        }
        long radiusSq = (long) radius * radius;
        int x0 = (int) Math.max(0L, (long) centerX - radius);
        int x1 = (int) Math.min(width - 1L, (long) centerX + radius);
        int y0 = (int) Math.max(0L, (long) centerY - radius);
        int y1 = (int) Math.min(height - 1L, (long) centerY + radius);
        int found = centerId;
        long best = Long.MAX_VALUE;
        for (int y = y0; y <= y1; y++) {
            int dy = y - centerY;
            for (int x = x0; x <= x1; x++) {
                int dx = x - centerX;
                long distSq = (long) dx * dx + (long) dy * dy;
                if (distSq > radiusSq) {
                    continue;
                }
                int id = ids[y * width + x];
                if (id < StandGeometry.ID_SIGN_FIRST || id > StandGeometry.ID_SIGN_LAST) {
                    continue;
                }
                if (distSq < best || (distSq == best && id < found)) {
                    best = distSq;
                    found = id;
                }
            }
        }
        return found;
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

    /** Предел пикселей кадра: масштаб и MSAA выбираются статически от размера (без лестницы качества). */
    public static final int PIXEL_LIMIT = 5_000_000;

    /** Размер буфера кадра в физических пикселях экрана (HiDPI): логический размер × масштаб устройства. */
    public static int[] physicalSize(int width, int height, double scaleX, double scaleY) {
        double sx = scaleX > 0.0 ? scaleX : 1.0;
        double sy = scaleY > 0.0 ? scaleY : 1.0;
        return new int[] {
                Math.max(1, (int) Math.round(Math.max(1, width) * sx)),
                Math.max(1, (int) Math.round(Math.max(1, height) * sy))};
    }

    /** Размер кадра после ограничения {@link #PIXEL_LIMIT}: масштаб ≤ 1, стороны не меньше 16 px. */
    public static int[] cappedSize(int width, int height) {
        double scale = Math.min(1.0, Math.sqrt(PIXEL_LIMIT / (double) Math.max(1, width * height)));
        return new int[] {
                Math.max(16, (int) Math.round(width * scale)),
                Math.max(16, (int) Math.round(height * scale))};
    }

    /** MSAA: 4 сэмпла, пока запрошенный размер не превышает {@link #PIXEL_LIMIT}, иначе без MSAA. */
    public static int sampleCount(int width, int height) {
        return (long) Math.max(1, width) * Math.max(1, height) <= PIXEL_LIMIT ? 4 : 0;
    }

    /** Колесо/трекпад: 0,15 лог-ед. зума на «щелчок» колеса; дробные щелчки (macOS трекпад) сохраняются. */
    public static StandCommand.Manipulate wheelZoom(double wheelRotation) {
        return new StandCommand.Manipulate(0f, 0f, 0f, 0f, 0f, (float) (wheelRotation * 0.15));
    }

    /** Перетаскивание мышью: модель следует за курсором (вправо тянет вправо, yaw растёт), dy — наклон камеры. */
    public static StandCommand dragOrbit(int dx, int dy) {
        return new StandCommand.Orbit(-dx * 0.5f, dy * 0.3f);
    }

    /** Захват мышью во вращении: первый шаг драга останавливает авто-вращение и переводит в ручной орбитинг. */
    public static boolean grabStopsRotation(StandRotationState state, boolean alreadyStopped) {
        return !alreadyStopped && state != null && state.rotating();
    }

    private static int argb(AppColor color) {
        return color == null ? 0 : 0xFF000000 | (color.r << 16) | (color.g << 8) | color.b;
    }
}
