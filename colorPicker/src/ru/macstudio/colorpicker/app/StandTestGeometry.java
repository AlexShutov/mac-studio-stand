package ru.macstudio.colorpicker.app;

import java.util.ArrayList;
import java.util.List;

import ru.macstudio.colorpicker.domain.model.StandGeometry;

/** Пробная геометрия, пока нет ассета: корпус 290×154×290 и четыре «выреза» на гранях (id 2, 3, 46, 47). */
public final class StandTestGeometry {
    private StandTestGeometry() {
    }

    public static StandGeometry create() {
        List<Float> positions = new ArrayList<>();
        List<Float> normals = new ArrayList<>();
        List<Integer> ids = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();
        List<StandGeometry.Part> parts = new ArrayList<>();
        addBox(positions, normals, ids, indices, parts, "walls", StandGeometry.ID_BODY, -145, 20, -145, 145, 154, 145);
        addBox(positions, normals, ids, indices, parts, "metal_base", StandGeometry.ID_METAL, -145, 0, -145, 145, 20, 145);
        addBox(positions, normals, ids, indices, parts, "window_01", 2, 143, 57, -30, 147, 97, 30);
        addBox(positions, normals, ids, indices, parts, "window_02", 3, -147, 57, -30, -143, 97, 30);
        addBox(positions, normals, ids, indices, parts, "sign_infinity", 46, -30, 57, 143, 30, 97, 147);
        addBox(positions, normals, ids, indices, parts, "sign_oiint", 47, -30, 57, -147, 30, 97, -143);
        float[] min = {-147f, 0f, -147f};
        float[] max = {147f, 154f, 147f};
        return new StandGeometry(floats(positions), floats(normals), ints(ids), ints(indices), min, max,
                parts.toArray(new StandGeometry.Part[0]));
    }

    private static void addBox(List<Float> positions, List<Float> normals, List<Integer> ids, List<Integer> indices,
                               List<StandGeometry.Part> parts, String name, int id,
                               float x0, float y0, float z0, float x1, float y1, float z1) {
        int vertexOffset = ids.size();
        int indexOffset = indices.size();
        float[][] faces = {
                {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, 1, 0, 0},
                {x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, -1, 0, 0},
                {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0},
                {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0},
                {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1},
                {x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1}};
        for (float[] face : faces) {
            int base = ids.size();
            for (int corner = 0; corner < 4; corner++) {
                positions.add(face[corner * 3]);
                positions.add(face[corner * 3 + 1]);
                positions.add(face[corner * 3 + 2]);
                normals.add(face[12]);
                normals.add(face[13]);
                normals.add(face[14]);
                ids.add(id);
            }
            indices.add(base);
            indices.add(base + 1);
            indices.add(base + 2);
            indices.add(base);
            indices.add(base + 2);
            indices.add(base + 3);
        }
        parts.add(new StandGeometry.Part(name, id, vertexOffset, ids.size() - vertexOffset, indexOffset,
                indices.size() - indexOffset));
    }

    private static float[] floats(List<Float> values) {
        float[] result = new float[values.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = values.get(i);
        }
        return result;
    }

    private static int[] ints(List<Integer> values) {
        int[] result = new int[values.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = values.get(i);
        }
        return result;
    }
}
