package ru.macstudio.colorpicker.data.asset;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

import ru.macstudio.colorpicker.domain.exception.StandGeometryException;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.model.StandLighting;

/** Разбор ассета stand.bin (формат MCS1 v1 и v2, little-endian). Не знает, откуда пришли байты. */
public final class StandBinParser {
    private static final int MAGIC = 0x3153434D;
    private static final int HEADER_BYTES = 44;
    private static final int VERSION_1 = 1;
    private static final int VERSION_2 = 2;
    private static final int LIGHTING_BYTES = 4 + 5 * 4
            + (StandLighting.WINDOW_COUNT * 3 + StandLighting.SIGN_LED_COUNT * 3
            + StandLighting.RIBBON_STATION_COUNT * 9 + StandLighting.NORMALIZED_COUNT * 3
            + StandLighting.NORMALIZED_COUNT) * 4
            + StandLighting.SIGN_COUNT * 2 * 4;

    private StandBinParser() {
    }

    public static StandGeometry parse(byte[] data) {
        check(data != null && data.length >= HEADER_BYTES + 4, "Файл ассета слишком короткий");
        ByteBuffer buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        check(buffer.getInt(0) == MAGIC, "Неверная сигнатура ассета (ожидалась MCS1)");
        int version = Short.toUnsignedInt(buffer.getShort(4));
        check(version == VERSION_1 || version == VERSION_2, "Неподдерживаемая версия ассета: " + version);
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
        long lightingBytes = version == VERSION_2 ? LIGHTING_BYTES : 0L;
        long expectedEnd = (long) offset + vertexCount * 28L + indexCount * 4L + lightingBytes + 4L;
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
        StandLighting lighting = version == VERSION_2
                ? parseLighting(data, buffer, offset)
                : StandLighting.empty();
        return new StandGeometry(positions, normals, ids, indices, min, max, parts, lighting);
    }

    private static StandLighting parseLighting(byte[] data, ByteBuffer buffer, int start) {
        check(start + LIGHTING_BYTES + 4 <= data.length, "Блок освещения обрывается");
        if (data[start] != 'L' || data[start + 1] != 'G' || data[start + 2] != 'T' || data[start + 3] != '2') {
            throw new StandGeometryException("Неверный блок освещения ассета (ожидался LGT2)");
        }
        int cursor = start + 4;
        int windowCount = buffer.getInt(cursor);
        int signCount = buffer.getInt(cursor + 4);
        int signLedCount = buffer.getInt(cursor + 8);
        int ribbonCount = buffer.getInt(cursor + 12);
        int gainCount = buffer.getInt(cursor + 16);
        cursor += 20;
        check(windowCount == StandLighting.WINDOW_COUNT, "Число LED окон в блоке освещения: " + windowCount);
        check(signCount == StandLighting.SIGN_COUNT, "Число групп знаков в блоке освещения: " + signCount);
        check(signLedCount == StandLighting.SIGN_LED_COUNT, "Число LED знаков в блоке освещения: " + signLedCount);
        check(ribbonCount == StandLighting.RIBBON_STATION_COUNT,
                "Число станций ленты в блоке освещения: " + ribbonCount);
        check(gainCount == StandLighting.NORMALIZED_COUNT, "Число нормализаций в блоке освещения: " + gainCount);
        float[] windowLeds = new float[windowCount * 3];
        for (int i = 0; i < windowLeds.length; i++) {
            windowLeds[i] = buffer.getFloat(cursor);
            cursor += 4;
        }
        int[] signStarts = new int[signCount];
        int[] signCounts = new int[signCount];
        for (int i = 0; i < signCount; i++) {
            signStarts[i] = buffer.getInt(cursor);
            cursor += 4;
        }
        for (int i = 0; i < signCount; i++) {
            signCounts[i] = buffer.getInt(cursor);
            cursor += 4;
        }
        int signLedSum = 0;
        for (int i = 0; i < signCount; i++) {
            check(signStarts[i] >= 0 && signCounts[i] >= 0
                            && signStarts[i] + signCounts[i] <= signLedCount,
                    "Группа знаков вне буфера LED: " + i);
            signLedSum += signCounts[i];
        }
        check(signLedSum == signLedCount, "Группы знаков покрывают не все LED: " + signLedSum);
        float[] signLeds = new float[signLedCount * 3];
        for (int i = 0; i < signLeds.length; i++) {
            signLeds[i] = buffer.getFloat(cursor);
            cursor += 4;
        }
        float[] ribbonPoints = readFloats(buffer, cursor, ribbonCount * 3);
        cursor += ribbonCount * 3 * 4;
        float[] ribbonTangents = readFloats(buffer, cursor, ribbonCount * 3);
        cursor += ribbonCount * 3 * 4;
        float[] ribbonNormals = readFloats(buffer, cursor, ribbonCount * 3);
        cursor += ribbonCount * 3 * 4;
        float[] gains = readFloats(buffer, cursor, gainCount * 3);
        cursor += gainCount * 3 * 4;
        float[] contrast = readFloats(buffer, cursor, gainCount);
        cursor += gainCount * 4;
        check(cursor + 4 == data.length, "Размер блока освещения не совпадает с форматом");
        for (float gain : gains) {
            check(Float.isFinite(gain) && gain > 0f, "Коэффициент усиления должен быть положительным: " + gain);
        }
        for (float k : contrast) {
            check(Float.isFinite(k) && k > 0f, "Контраст K должен быть положительным: " + k);
        }
        return new StandLighting(windowLeds, signLeds, signStarts, signCounts,
                ribbonPoints, ribbonTangents, ribbonNormals, gains, contrast);
    }

    private static float[] readFloats(ByteBuffer buffer, int start, int count) {
        float[] values = new float[count];
        int cursor = start;
        for (int i = 0; i < count; i++) {
            values[i] = buffer.getFloat(cursor);
            cursor += 4;
        }
        return values;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new StandGeometryException(message);
        }
    }
}
