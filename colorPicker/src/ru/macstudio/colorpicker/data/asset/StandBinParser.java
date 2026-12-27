package ru.macstudio.colorpicker.data.asset;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

import ru.macstudio.colorpicker.domain.exception.StandGeometryException;
import ru.macstudio.colorpicker.domain.model.StandGeometry;

/** Разбор ассета stand.bin (формат MCS1, little-endian). Не знает, откуда пришли байты. */
public final class StandBinParser {
    private static final int MAGIC = 0x3153434D;
    private static final int HEADER_BYTES = 44;

    private StandBinParser() {
    }

    public static StandGeometry parse(byte[] data) {
        check(data != null && data.length >= HEADER_BYTES + 4, "Файл ассета слишком короткий");
        ByteBuffer buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        check(buffer.getInt(0) == MAGIC, "Неверная сигнатура ассета (ожидалась MCS1)");
        int version = Short.toUnsignedInt(buffer.getShort(4));
        check(version == 1, "Неподдерживаемая версия ассета: " + version);
        CRC32 crc = new CRC32();
        crc.update(data, 0, data.length - 4);
        long stored = Integer.toUnsignedLong(buffer.getInt(data.length - 4));
        check(crc.getValue() == stored, "Контрольная сумма ассета не совпадает — файл повреждён");
        int partCount = buffer.getInt(8);
        int vertexCount = buffer.getInt(12);
        int indexCount = buffer.getInt(16);
        check(partCount >= 0 && partCount <= 10_000, "Число частей вне допустимого: " + partCount);
        check(vertexCount >= 0 && vertexCount <= 20_000_000, "Число вершин вне допустимого: " + vertexCount);
        check(indexCount >= 0 && indexCount <= 60_000_000, "Число индексов вне допустимого: " + indexCount);
        float[] min = {buffer.getFloat(20), buffer.getFloat(24), buffer.getFloat(28)};
        float[] max = {buffer.getFloat(32), buffer.getFloat(36), buffer.getFloat(40)};
        int offset = HEADER_BYTES;
        StandGeometry.Part[] parts = new StandGeometry.Part[partCount];
        for (int i = 0; i < partCount; i++) {
            check(offset + 2 <= data.length, "Таблица частей обрывается");
            int nameLength = Short.toUnsignedInt(buffer.getShort(offset));
            offset += 2;
            check(offset + nameLength + 20 <= data.length, "Таблица частей обрывается");
            String name = new String(data, offset, nameLength, StandardCharsets.UTF_8);
            offset += nameLength;
            parts[i] = new StandGeometry.Part(name, buffer.getInt(offset), buffer.getInt(offset + 4),
                    buffer.getInt(offset + 8), buffer.getInt(offset + 12), buffer.getInt(offset + 16));
            offset += 20;
        }
        long expectedEnd = (long) offset + vertexCount * 28L + indexCount * 4L + 4L;
        check(expectedEnd == data.length, "Размер данных не совпадает с заголовком");
        float[] positions = new float[vertexCount * 3];
        float[] normals = new float[vertexCount * 3];
        int[] ids = new int[vertexCount];
        for (int v = 0; v < vertexCount; v++) {
            positions[v * 3] = buffer.getFloat(offset);
            positions[v * 3 + 1] = buffer.getFloat(offset + 4);
            positions[v * 3 + 2] = buffer.getFloat(offset + 8);
            normals[v * 3] = buffer.getFloat(offset + 12);
            normals[v * 3 + 1] = buffer.getFloat(offset + 16);
            normals[v * 3 + 2] = buffer.getFloat(offset + 20);
            ids[v] = (int) buffer.getFloat(offset + 24);
            offset += 28;
        }
        int[] indices = new int[indexCount];
        for (int i = 0; i < indexCount; i++) {
            indices[i] = buffer.getInt(offset);
            offset += 4;
        }
        return new StandGeometry(positions, normals, ids, indices, min, max, parts);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new StandGeometryException(message);
        }
    }
}
