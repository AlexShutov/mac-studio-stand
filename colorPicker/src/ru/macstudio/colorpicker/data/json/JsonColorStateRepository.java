package ru.macstudio.colorpicker.data.json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Optional;

import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;
import ru.macstudio.colorpicker.domain.service.PaletteService;

/**
 * Файловый адаптер порта {@link ColorStateRepository}: читает и пишет colors.json в UTF-8,
 * создаёт родительские каталоги, ошибки I/O и формата переводит в unchecked {@link StorageException}.
 */
public final class JsonColorStateRepository implements ColorStateRepository {

    private final Path target;
    private final ColorJsonMapper mapper;

    public JsonColorStateRepository(Path target, PaletteService paletteService) {
        if (target == null) {
            throw new IllegalArgumentException("Путь сохранения не задан");
        }
        this.target = target.toAbsolutePath().normalize();
        this.mapper = new ColorJsonMapper(paletteService);
    }

    @Override
    public Optional<ColorState> load() throws StorageException {
        if (!Files.exists(target)) {
            return Optional.empty();
        }
        try {
            String text = Files.readString(target, StandardCharsets.UTF_8);
            Object root = Json.parse(text);
            return Optional.of(mapper.readState(root));
        } catch (StorageException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new StorageException(ex.getMessage(), ex);
        } catch (RuntimeException ex) {
            throw new StorageException(ex.getMessage(), ex);
        }
    }

    @Override
    public void save(ColorState state) throws StorageException {
        if (state == null) {
            throw new IllegalArgumentException("Состояние не задано");
        }
        try {
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(target, mapper.toJson(state), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        } catch (IOException ex) {
            throw new StorageException(ex.getMessage(), ex);
        }
    }

    @Override
    public String locationDescription() {
        return target.toString();
    }

    public Path path() {
        return target;
    }
}
