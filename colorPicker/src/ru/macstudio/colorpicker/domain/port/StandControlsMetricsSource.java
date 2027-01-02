package ru.macstudio.colorpicker.domain.port;

import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;

/** Источник параметров GL-панели кнопок и панели визуализации; реализация — в data. */
public interface StandControlsMetricsSource {
    StandControlsMetrics load();
}
