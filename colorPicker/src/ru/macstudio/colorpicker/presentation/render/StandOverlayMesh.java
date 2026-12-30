package ru.macstudio.colorpicker.presentation.render;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.model.StandLighting;
import ru.macstudio.colorpicker.presentation.controller.StandCamera;

/**
 * Синтетический меш визуализации вне ассета: лента нижней подсветки (id 62, по 96 станциям
 * StandLighting) и стол (id 63, диск r=360 мм на y=−12,2 с плавным краем — под ножками Ø80×5 мм,
 * которые опускают наружную сторону основания с y=−7 до y=−12). Тот же формат вершин
 * (pos xyz, normal xyz, id), что у основного меша; в тень не входит, в ID-проходе участвует
 * для кликов (лента id 62, стол id 63).
 */
public final class StandOverlayMesh {
    public static final float TABLE_Y = -12.2f;
    public static final float TABLE_RADIUS = StandCamera.TABLE_RADIUS;
    public static final float RIBBON_WIDTH = 2f;
    private static final int TABLE_SEGMENTS = 96;

    private final int vao;
    private final int vbo;
    private final int ibo;
    private final int ribbonIndexCount;
    private final int tableIndexOffset;
    private final int tableIndexCount;

    public StandOverlayMesh(StandLighting lighting) {
        List<float[]> vertices = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();
        int ribbonCount = lighting == null || lighting.isEmpty() ? 0 : StandLighting.RIBBON_STATION_COUNT;
        for (int k = 0; k < ribbonCount; k++) {
            float x = lighting.ribbonPoints[k * 3];
            float y = lighting.ribbonPoints[k * 3 + 1];
            float z = lighting.ribbonPoints[k * 3 + 2];
            float radial = (float) Math.sqrt(x * x + z * z);
            float rx = radial < 1e-5f ? 1f : x / radial;
            float rz = radial < 1e-5f ? 0f : z / radial;
            float nx = rx * 0.70710677f;
            float ny = -0.70710677f;
            float nz = rz * 0.70710677f;
            float half = RIBBON_WIDTH * 0.5f;
            vertices.add(new float[] {x - rx * half, y, z - rz * half, nx, ny, nz, StandGeometry.ID_RIBBON});
            vertices.add(new float[] {x + rx * half, y, z + rz * half, nx, ny, nz, StandGeometry.ID_RIBBON});
        }
        for (int k = 0; k < ribbonCount; k++) {
            int a = k * 2;
            int b = a + 1;
            int c = ((k + 1) % ribbonCount) * 2;
            int d = c + 1;
            indices.add(a);
            indices.add(b);
            indices.add(c);
            indices.add(b);
            indices.add(d);
            indices.add(c);
        }
        ribbonIndexCount = indices.size();
        int center = vertices.size();
        vertices.add(new float[] {0f, TABLE_Y, 0f, 0f, 1f, 0f, StandGeometry.ID_TABLE});
        for (int k = 0; k < TABLE_SEGMENTS; k++) {
            double angle = Math.PI * 2.0 * k / TABLE_SEGMENTS;
            float x = (float) (Math.cos(angle) * TABLE_RADIUS);
            float z = (float) (Math.sin(angle) * TABLE_RADIUS);
            vertices.add(new float[] {x, TABLE_Y, z, 0f, 1f, 0f, StandGeometry.ID_TABLE});
        }
        tableIndexOffset = indices.size();
        for (int k = 0; k < TABLE_SEGMENTS; k++) {
            int a = center + 1 + k;
            int b = center + 1 + (k + 1) % TABLE_SEGMENTS;
            indices.add(center);
            indices.add(a);
            indices.add(b);
        }
        tableIndexCount = indices.size() - tableIndexOffset;

        float[] data = new float[vertices.size() * 7];
        for (int i = 0; i < vertices.size(); i++) {
            System.arraycopy(vertices.get(i), 0, data, i * 7, 7);
        }
        int[] indexArray = new int[indices.size()];
        for (int i = 0; i < indices.size(); i++) {
            indexArray[i] = indices.get(i);
        }
        vao = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(vao);
        vbo = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, data, GL15.GL_STATIC_DRAW);
        ibo = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ibo);
        GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, indexArray, GL15.GL_STATIC_DRAW);
        GL20.glEnableVertexAttribArray(0);
        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 28, 0L);
        GL20.glEnableVertexAttribArray(1);
        GL20.glVertexAttribPointer(1, 3, GL11.GL_FLOAT, false, 28, 12L);
        GL20.glEnableVertexAttribArray(2);
        GL20.glVertexAttribPointer(2, 1, GL11.GL_FLOAT, false, 28, 24L);
        GL30.glBindVertexArray(0);
    }

    public void drawRibbon() {
        if (ribbonIndexCount == 0) {
            return;
        }
        GL30.glBindVertexArray(vao);
        GL11.glDrawElements(GL11.GL_TRIANGLES, ribbonIndexCount, GL12.GL_UNSIGNED_INT, 0L);
        GL30.glBindVertexArray(0);
    }

    public void drawTable() {
        GL30.glBindVertexArray(vao);
        GL11.glDrawElements(GL11.GL_TRIANGLES, tableIndexCount, GL12.GL_UNSIGNED_INT,
                (long) tableIndexOffset * 4L);
        GL30.glBindVertexArray(0);
    }

    public void dispose() {
        GL30.glDeleteVertexArrays(vao);
        GL15.glDeleteBuffers(vbo);
        GL15.glDeleteBuffers(ibo);
    }
}
