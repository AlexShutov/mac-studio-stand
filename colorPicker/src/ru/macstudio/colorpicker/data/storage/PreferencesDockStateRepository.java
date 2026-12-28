package ru.macstudio.colorpicker.data.storage;

import java.util.Optional;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import ru.macstudio.colorpicker.domain.model.DockState;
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
}
