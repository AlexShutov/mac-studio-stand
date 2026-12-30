package ru.macstudio.colorpicker.domain.port;

import ru.macstudio.colorpicker.domain.model.ThemeCatalogModel;

/** Порт источника встроенных тем приложения. */
public interface ThemeSource {
    ThemeCatalogModel loadCatalog();
}
