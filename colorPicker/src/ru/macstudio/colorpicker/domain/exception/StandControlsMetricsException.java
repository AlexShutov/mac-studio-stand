package ru.macstudio.colorpicker.domain.exception;

/** Ресурс параметров панели отсутствует, повреждён или содержит невалидные значения. */
public class StandControlsMetricsException extends RuntimeException {
    public StandControlsMetricsException(String message) {
        super(message);
    }

    public StandControlsMetricsException(String message, Throwable cause) {
        super(message, cause);
    }
}
