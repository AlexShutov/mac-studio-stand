package ru.macstudio.colorpicker.domain.model;

import java.util.List;
import java.util.Optional;

/** Каталог валидных тем в порядке catalog.txt и предупреждения загрузчика. */
public final class ThemeCatalogModel {
    private final List<ThemeModel> themes;
    private final List<String> warnings;

    public ThemeCatalogModel(List<ThemeModel> themes, List<String> warnings) {
        this.themes = themes == null ? List.of() : List.copyOf(themes);
        this.warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }

    public List<ThemeModel> themes() {
        return themes;
    }

    public List<String> warnings() {
        return warnings;
    }

    public Optional<ThemeModel> find(String id) {
        if (id == null) {
            return Optional.empty();
        }
        for (ThemeModel theme : themes) {
            if (theme.id().equals(id)) {
                return Optional.of(theme);
            }
        }
        return Optional.empty();
    }

    public boolean isEmpty() {
        return themes.isEmpty();
    }
}
