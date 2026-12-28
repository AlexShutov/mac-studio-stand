package ru.macstudio.colorpicker.data.storage;

import java.util.Optional;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import ru.macstudio.colorpicker.domain.port.ThemeRepository;

/** Хранение выбранной темы в системном Preferences: узел macstudio/colorpicker/theme, ключ themeId. */
public final class PreferencesThemeRepository implements ThemeRepository {
    public static final String NODE_PATH = "macstudio/colorpicker/theme";
    private static final String KEY_THEME_ID = "themeId";

    private final Preferences node;

    public PreferencesThemeRepository() {
        this(Preferences.userRoot().node(NODE_PATH));
    }

    public PreferencesThemeRepository(Preferences node) {
        if (node == null) {
            throw new IllegalArgumentException("Узел Preferences не задан");
        }
        this.node = node;
    }

    @Override
    public Optional<String> loadThemeId() {
        try {
            String value = node.get(KEY_THEME_ID, null);
            if (value == null || value.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(value.trim());
        } catch (IllegalStateException | SecurityException ex) {
            return Optional.empty();
        }
    }

    @Override
    public void saveThemeId(String themeId) {
        if (themeId == null || themeId.isBlank()) {
            return;
        }
        try {
            node.put(KEY_THEME_ID, themeId.trim());
            node.flush();
        } catch (BackingStoreException | IllegalStateException | SecurityException ignored) {
            // Ошибка хранилища не должна ронять приложение: тема уже применена в текущем сеансе.
        }
    }
}
