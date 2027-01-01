package ru.macstudio.colorpicker.presentation.view;

import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import javax.swing.Timer;

import ru.macstudio.colorpicker.domain.model.WindowBounds;
import ru.macstudio.colorpicker.domain.port.DockStateRepository;
import ru.macstudio.colorpicker.presentation.controller.WindowBoundsController;

/**
 * Хост границ главного окна: выбор стартового экрана по сохранённому id, debounce-таймер 350 мс и
 * запись границ в {@link DockStateRepository}, отслеживание смены экрана, запоминание пристыкованных
 * границ при отстыковке и планирование границ через {@link WindowBoundsController}.
 */
public final class WindowBoundsHost {
    private final WindowShell window;
    private final DockStateRepository repository;
    private final Timer boundsSaveTimer;
    private String lastScreenId;
    private Rectangle dockedWindowBounds;
    private Rectangle dockedDefaultBounds;

    public WindowBoundsHost(WindowShell window, DockStateRepository repository) {
        if (window == null) {
            throw new IllegalArgumentException("Окно не задано");
        }
        this.window = window;
        this.repository = repository;
        boundsSaveTimer = new Timer(WindowBoundsController.SAVE_DELAY_MS, e -> persistWindowBounds());
        boundsSaveTimer.setRepeats(false);
        boundsSaveTimer.setCoalesce(true);
    }

    /**
     * Стартовый план окна: выбирает экран по сохранённому id (или экран по умолчанию), записывает
     * выбранный экран, запоминает стартовые docked-границы и возвращает границы/минимум по политике.
     */
    public WindowBoundsController.BoundsPlan planStartup(boolean docked, int decoW, int decoH,
                                                         int dockedContentW, int dockedContentH,
                                                         int compactContentW, int compactContentH,
                                                         WindowBoundsController.LayoutMinimum minimum) {
        return planStartup(docked, decoW, decoH, dockedContentW, dockedContentH, compactContentW,
                compactContentH, minimum, false);
    }

    /**
     * Стартовый план окна с приоритетом полных контролов: при {@code preferScreenFit} слишком сжатые
     * сохранённые границы на маленьком экране заменяются экранным планом (полные таблицы + уменьшенная вьюшка).
     */
    public WindowBoundsController.BoundsPlan planStartup(boolean docked, int decoW, int decoH,
                                                         int dockedContentW, int dockedContentH,
                                                         int compactContentW, int compactContentH,
                                                         WindowBoundsController.LayoutMinimum minimum,
                                                         boolean preferScreenFit) {
        GraphicsConfiguration config = startupConfiguration();
        String chosenScreenId = config.getDevice() == null ? null : config.getDevice().getIDstring();
        if (repository != null && chosenScreenId != null && !chosenScreenId.isBlank()) {
            repository.saveScreenId(chosenScreenId);
        }
        lastScreenId = chosenScreenId;
        Rectangle screenRect = logicalScreenBounds(config);
        Insets insets = screenInsets(config);
        dockedDefaultBounds = WindowBoundsController.contentBoundsOnScreen(screenRect, insets,
                dockedContentW + decoW, dockedContentH + decoH);
        Rectangle savedMain = loadSavedBounds();
        return WindowBoundsController.startupBounds(docked, savedMain, screenRect, insets, decoW, decoH,
                dockedContentW, dockedContentH, compactContentW, compactContentH, minimum, preferScreenFit);
    }

    /** Рабочая область стартового экрана (логические координаты, минус меню-бар/панель задач). */
    public Rectangle startupUsableBounds() {
        GraphicsConfiguration config = startupConfiguration();
        return WindowBoundsController.usableBounds(logicalScreenBounds(config), screenInsets(config));
    }

    /** Сохранённая позиция перегородки между 3D и таблицами или -1, если не задана. */
    public int savedDividerLeftCellWidth() {
        if (repository == null) {
            return -1;
        }
        return repository.loadDividerLeftCellWidth().orElse(-1);
    }

    /** Сохранить позицию перегородки между 3D и таблицами. */
    public void saveDividerLeftCellWidth(int leftCellWidth) {
        if (repository != null) {
            repository.saveDividerLeftCellWidth(leftCellWidth);
        }
    }

    /** План пристыковки по запомненным docked-границам или стартовым границам. */
    public WindowBoundsController.BoundsPlan planDocked(int decoW, int decoH, int dockedContentW,
                                                        int dockedContentH,
                                                        WindowBoundsController.LayoutMinimum minimum) {
        Rectangle screen = currentScreenBounds();
        return WindowBoundsController.dockedBounds(screen, window.getBounds(), dockedWindowBounds,
                dockedDefaultBounds, dockedContentW, dockedContentH, decoW, decoH, minimum);
    }

    /** План отстыковки; при rememberDocked текущие границы запоминаются как docked-границы окна. */
    public WindowBoundsController.BoundsPlan planCompact(boolean rememberDocked, int decoW, int decoH,
                                                         int compactContentW, int compactContentH,
                                                         WindowBoundsController.LayoutMinimum minimum) {
        if (rememberDocked && window.getBounds() != null) {
            dockedWindowBounds = window.getBounds();
        }
        Rectangle screen = currentScreenBounds();
        return WindowBoundsController.compactBounds(screen, window.getBounds(), compactContentW,
                compactContentH, decoW, decoH, minimum);
    }

    /** Перезапускает debounce сохранения границ, если текущее состояние окна разрешает запись. */
    public void scheduleSave(boolean allowed) {
        if (!allowed || boundsSaveTimer == null) {
            return;
        }
        boundsSaveTimer.restart();
    }

    /** Останавливает отложенное сохранение границ (например, при закрытии окна). */
    public void stopDebounce() {
        boundsSaveTimer.stop();
    }

    /** Немедленно сохраняет текущие границы окна. */
    public void saveNow() {
        persistWindowBounds();
    }

    /** Сохраняет id текущего экрана, только если он изменился с прошлой записи. */
    public void persistScreenId() {
        if (repository == null) {
            return;
        }
        GraphicsConfiguration gc = window.getGraphicsConfiguration();
        if (gc == null || gc.getDevice() == null) {
            return;
        }
        String id = gc.getDevice().getIDstring();
        if (id != null && !id.isBlank() && !id.equals(lastScreenId)) {
            repository.saveScreenId(id);
            lastScreenId = id;
        }
    }

    private GraphicsConfiguration startupConfiguration() {
        try {
            GraphicsEnvironment env = GraphicsEnvironment.getLocalGraphicsEnvironment();
            GraphicsDevice[] devices = env.getScreenDevices();
            if (devices != null && devices.length > 0) {
                String[] screenIds = new String[devices.length];
                GraphicsDevice defaultDevice = env.getDefaultScreenDevice();
                int defaultIndex = 0;
                for (int i = 0; i < devices.length; i++) {
                    screenIds[i] = devices[i].getIDstring();
                    if (defaultDevice != null && (devices[i] == defaultDevice || devices[i].equals(defaultDevice))) {
                        defaultIndex = i;
                    }
                }
                GraphicsConfiguration windowConfig = window.getGraphicsConfiguration();
                if (windowConfig != null && !matchesAnyDeviceBounds(windowConfig, devices)) {
                    // Экран окна не из перечисления среды (например, тестовая/виртуальная конфигурация):
                    // работаем по конфигурации окна, не подменяя её физическим экраном машины.
                    return windowConfig;
                }
                String savedId = repository == null ? null : repository.loadScreenId().orElse(null);
                int index = WindowBoundsController.screenIndex(screenIds, defaultIndex, savedId);
                GraphicsConfiguration chosen = devices[index].getDefaultConfiguration();
                if (chosen != null) {
                    return chosen;
                }
            }
        } catch (RuntimeException ex) {
            // Если список экранов недоступен, падаем на конфигурацию окна / экран по умолчанию.
        }
        GraphicsConfiguration fallback = window.getGraphicsConfiguration();
        if (fallback != null) {
            return fallback;
        }
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
    }

    private static boolean matchesAnyDeviceBounds(GraphicsConfiguration windowConfig, GraphicsDevice[] devices) {
        Rectangle bounds = windowConfig.getBounds();
        if (bounds == null) {
            return true;
        }
        for (GraphicsDevice device : devices) {
            GraphicsConfiguration config = device == null ? null : device.getDefaultConfiguration();
            if (config != null && bounds.equals(config.getBounds())) {
                return true;
            }
        }
        return false;
    }

    private Rectangle loadSavedBounds() {
        if (repository == null) {
            return null;
        }
        WindowBounds saved = repository.loadWindowBounds().orElse(null);
        return saved == null ? null : new Rectangle(saved.x(), saved.y(), saved.width(), saved.height());
    }

    private void persistWindowBounds() {
        if (repository == null) {
            return;
        }
        Rectangle bounds = window.getBounds();
        if (bounds == null) {
            return;
        }
        repository.saveWindowBounds(new WindowBounds(bounds.x, bounds.y, bounds.width, bounds.height));
    }

    /**
     * Логические границы экрана для координат Swing-окна. {@link GraphicsConfiguration#getBounds()}
     * уже возвращает размеры в логических координатах (на Windows HiDPI 2560x1440 при масштабе 1.5),
     * а defaultTransform переводит их в физические пиксели — деление на масштаб давало двойное масштабирование.
     */
    private static Rectangle logicalScreenBounds(GraphicsConfiguration config) {
        Rectangle bounds = config.getBounds();
        return new Rectangle(bounds.x, bounds.y, Math.max(1, bounds.width), Math.max(1, bounds.height));
    }

    private static Insets screenInsets(GraphicsConfiguration config) {
        try {
            return Toolkit.getDefaultToolkit().getScreenInsets(config);
        } catch (RuntimeException ex) {
            return new Insets(0, 0, 0, 0);
        }
    }

    private Rectangle currentScreenBounds() {
        GraphicsConfiguration config = window.getGraphicsConfiguration();
        if (config != null) {
            return logicalScreenBounds(config);
        }
        try {
            return logicalScreenBounds(GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration());
        } catch (RuntimeException ex) {
            return new Rectangle(0, 0, 1, 1);
        }
    }
}
