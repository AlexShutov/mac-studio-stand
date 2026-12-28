package ru.macstudio.colorpicker.domain.port;

import java.util.Optional;

/** Порт хранения выбранной пользователем темы. */
public interface ThemeRepository {
    Optional<String> loadThemeId();

    void saveThemeId(String themeId);
}
