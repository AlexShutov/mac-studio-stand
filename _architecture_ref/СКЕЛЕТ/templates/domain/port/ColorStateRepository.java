package ru.macstudio.colorpicker.domain.port;

import java.util.Optional;

import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.ColorState;

/**
 * Порт сохранения состояния выбора цветов.
 *
 * <p>Контракт:
 * <ul>
 *   <li>{@link #load()} — пустой файл/отсутствие → {@link Optional#empty()};
 *       ошибка формата или чтения → {@link StorageException}.</li>
 *   <li>{@link #save(ColorState)} — либо сохраняет целиком, либо бросает
 *       {@link StorageException}; молчаливый пропуск записи запрещён.</li>
 *   <li>{@link #locationDescription()} — человекочитаемое описание места
 *       сохранения для статуса/диалога; домен не работает с {@code java.nio.file.Path}.</li>
 * </ul>
 *
 * <p>Реализация — в {@code data} (например, {@code JsonColorStateRepository}).</p>
 */
public interface ColorStateRepository {

    Optional<ColorState> load() throws StorageException;

    void save(ColorState state) throws StorageException;

    String locationDescription();
}
