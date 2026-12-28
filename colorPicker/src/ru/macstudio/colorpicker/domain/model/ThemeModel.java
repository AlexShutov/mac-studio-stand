package ru.macstudio.colorpicker.domain.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Неизменяемая модель темы: id, отображаемое имя и упорядоченные свойства темы. */
public final class ThemeModel {
    private final String id;
    private final String displayName;
    private final Map<String, String> properties;

    public ThemeModel(String id, String displayName, Map<String, String> properties) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id темы не задан");
        }
        if (properties == null) {
            throw new IllegalArgumentException("Свойства темы не заданы");
        }
        this.id = id;
        this.displayName = displayName == null || displayName.isBlank() ? id : displayName;
        this.properties = Collections.unmodifiableMap(new LinkedHashMap<>(properties));
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    /** Неизменяемая карта свойств с сохранением порядка вставки. */
    public Map<String, String> properties() {
        return properties;
    }

    public String property(String key) {
        return properties.get(key);
    }

    public boolean hasProperty(String key) {
        return properties.containsKey(key);
    }
}
