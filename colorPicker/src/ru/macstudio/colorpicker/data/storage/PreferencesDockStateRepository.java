package ru.macstudio.colorpicker.data.storage;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import ru.macstudio.colorpicker.domain.model.DockState;
import ru.macstudio.colorpicker.domain.model.WindowBounds;
import ru.macstudio.colorpicker.domain.port.DockStateRepository;

/** Состояние пристыковки в Preferences пользователя. */
public final class PreferencesDockStateRepository implements DockStateRepository {
    private static final String NODE = "macstudio/colorpicker/stand";

    private final Preferences preferences;

    public PreferencesDockStateRepository() {
        this(Preferences.userRoot().node(NODE));
    }

    public PreferencesDockStateRepository(Preferences preferences) {
        this.preferences = preferences;
    }

    @Override
    public Optional<DockState> load() {
        try {
            if (!preferences.getBoolean("present", false)) {
                return Optional.empty();
            }
            return Optional.of(new DockState(preferences.getBoolean("docked", true), preferences.getInt("x", 0),
                    preferences.getInt("y", 0), preferences.getInt("width", 960),
                    preferences.getInt("height", 640)));
        } catch (IllegalStateException ex) {
            return Optional.empty();
        }
    }

    @Override
    public void save(DockState state) {
        try {
            preferences.putBoolean("present", true);
            preferences.putBoolean("docked", state.docked());
            preferences.putInt("x", state.x());
            preferences.putInt("y", state.y());
            preferences.putInt("width", state.width());
            preferences.putInt("height", state.height());
            preferences.flush();
        } catch (IllegalStateException | BackingStoreException ex) {
            // Состояние окна не критично: если хранилище недоступно, оно просто не запомнится.
        }
    }

    @Override
    public Optional<String> loadScreenId() {
        try {
            String screenId = preferences.get("screenId", null);
            return screenId == null || screenId.isBlank() ? Optional.empty() : Optional.of(screenId);
        } catch (IllegalStateException ex) {
            return Optional.empty();
        }
    }

    @Override
    public void saveScreenId(String screenId) {
        try {
            if (screenId == null || screenId.isBlank()) {
                preferences.remove("screenId");
            } else {
                preferences.put("screenId", screenId);
            }
            preferences.flush();
        } catch (IllegalStateException | BackingStoreException ex) {
            // Идентификатор экрана не критичен: если хранилище недоступно, он просто не запомнится.
        }
    }

    @Override
    public Optional<WindowBounds> loadWindowBounds() {
        try {
            if (!preferences.getBoolean("mainWindowPresent", false)) {
                return Optional.empty();
            }
            int width = preferences.getInt("mainWindowWidth", 0);
            int height = preferences.getInt("mainWindowHeight", 0);
            if (width <= 0 || height <= 0) {
                return Optional.empty();
            }
            return Optional.of(new WindowBounds(preferences.getInt("mainWindowX", 0),
                    preferences.getInt("mainWindowY", 0), width, height));
        } catch (IllegalStateException ex) {
            return Optional.empty();
        }
    }

    @Override
    public void saveWindowBounds(WindowBounds bounds) {
        if (bounds == null) {
            return;
        }
        try {
            preferences.putBoolean("mainWindowPresent", true);
            preferences.putInt("mainWindowX", bounds.x());
            preferences.putInt("mainWindowY", bounds.y());
            preferences.putInt("mainWindowWidth", bounds.width());
            preferences.putInt("mainWindowHeight", bounds.height());
            preferences.flush();
        } catch (IllegalStateException | BackingStoreException ex) {
            // Границы главного окна не критичны: если хранилище недоступно, они просто не запомнятся.
        }
    }

    @Override
    public OptionalInt loadDividerLeftCellWidth() {
        try {
            int width = preferences.getInt("dividerLeftCellWidth", -1);
            return width > 0 ? OptionalInt.of(width) : OptionalInt.empty();
        } catch (IllegalStateException ex) {
            return OptionalInt.empty();
        }
    }

    @Override
    public void saveDividerLeftCellWidth(int leftCellWidth) {
        try {
            if (leftCellWidth <= 0) {
                preferences.remove("dividerLeftCellWidth");
            } else {
                preferences.putInt("dividerLeftCellWidth", leftCellWidth);
            }
            preferences.flush();
        } catch (IllegalStateException | BackingStoreException ex) {
            // Позиция перегородки не критична: если хранилище недоступно, она просто не запомнится.
        }
    }
}
