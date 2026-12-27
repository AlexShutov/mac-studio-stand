package ru.macstudio.colorpicker.domain.port;

import ru.macstudio.colorpicker.domain.model.StandGeometry;

/** Источник геометрии подставки; реализация — в data. */
public interface StandGeometrySource {
    StandGeometry load();
}
