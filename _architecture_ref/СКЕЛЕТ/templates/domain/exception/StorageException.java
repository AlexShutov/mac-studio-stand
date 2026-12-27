package ru.macstudio.colorpicker.domain.exception;

/**
 * Ошибка чтения/записи хранилища состояния (недоступный путь, ошибка формата,
 * сбой ввода-вывода). Unchecked: домен и порт не зависят от java.io.IOException.
 */
public class StorageException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
