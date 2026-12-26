package ru.macstudio.colorpicker.domain.exception;

/** Ассет геометрии подставки отсутствует, повреждён или не разбирается. */
public class StandGeometryException extends RuntimeException {
    public StandGeometryException(String message) {
        super(message);
    }

    public StandGeometryException(String message, Throwable cause) {
        super(message, cause);
    }
}
