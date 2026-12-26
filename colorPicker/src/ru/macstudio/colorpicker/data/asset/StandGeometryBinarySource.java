package ru.macstudio.colorpicker.data.asset;

import java.io.IOException;
import java.io.InputStream;

import ru.macstudio.colorpicker.domain.exception.StandGeometryException;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.port.StandGeometrySource;

/** Читает ассет из ресурса classpath (внутри jar: assets/stand.bin). */
public final class StandGeometryBinarySource implements StandGeometrySource {
    private final String resourceName;

    public StandGeometryBinarySource() {
        this("/assets/stand.bin");
    }

    public StandGeometryBinarySource(String resourceName) {
        this.resourceName = resourceName;
    }

    @Override
    public StandGeometry load() {
        try (InputStream input = StandGeometryBinarySource.class.getResourceAsStream(resourceName)) {
            if (input == null) {
                throw new StandGeometryException("Ресурс геометрии не найден: " + resourceName);
            }
            return StandBinParser.parse(input.readAllBytes());
        } catch (IOException ex) {
            throw new StandGeometryException("Не удалось прочитать " + resourceName, ex);
        }
    }
}
