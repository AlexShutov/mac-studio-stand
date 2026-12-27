package ru.macstudio.colorpicker.domain.port;

import java.util.Optional;

import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.ColorState;

/**
 * Порт сохранения состояния выбора цветов.
 *
 * <ul>
 *   <li>{@link #load()} — отсутствие файла → {@link Optional#empty()};
 *       ошибка формата или чтения → {@link StorageException}.</li>
 *   <li>{@link #save(ColorState)} — либо сохраняет целиком, либо бросает
 *       {@link StorageException}; молчаливый пропуск записи запрещён.</li>
 *   <li>{@link #locationDescription()} — человекочитаемое описание места сохранения;
 *       домен не работает с {@code java.nio.file.Path}.</li>
 * </ul>
 */
public interface ColorStateRepository {

    Optional<ColorState> load() throws StorageException;

    void save(ColorState state) throws StorageException;

    String locationDescription();
}
