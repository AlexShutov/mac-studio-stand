package ru.macstudio.colorpicker.presentation.render;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import ru.macstudio.colorpicker.domain.model.StandGeometry;

/** Меш на GPU: один VAO, вершины (pos xyz, normal xyz, id) по 28 байт, индексы uint. */
public final class StandGpuMesh {
    private final int vao;
    private final int vbo;
    private final int ibo;
    private final int indexCount;

    public StandGpuMesh(StandGeometry geometry) {
        int count = geometry.ids.length;
        float[] data = new float[count * 7];
        for (int i = 0; i < count; i++) {
            data[i * 7] = geometry.positions[i * 3];
            data[i * 7 + 1] = geometry.positions[i * 3 + 1];
            data[i * 7 + 2] = geometry.positions[i * 3 + 2];
            data[i * 7 + 3] = geometry.normals[i * 3];
            data[i * 7 + 4] = geometry.normals[i * 3 + 1];
            data[i * 7 + 5] = geometry.normals[i * 3 + 2];
            data[i * 7 + 6] = geometry.ids[i];
        }
        vao = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(vao);
        vbo = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, data, GL15.GL_STATIC_DRAW);
        ibo = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ibo);
        GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, geometry.indices, GL15.GL_STATIC_DRAW);
        GL20.glEnableVertexAttribArray(0);
        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 28, 0L);
        GL20.glEnableVertexAttribArray(1);
        GL20.glVertexAttribPointer(1, 3, GL11.GL_FLOAT, false, 28, 12L);
        GL20.glEnableVertexAttribArray(2);
        GL20.glVertexAttribPointer(2, 1, GL11.GL_FLOAT, false, 28, 24L);
        GL30.glBindVertexArray(0);
        indexCount = geometry.indices.length;
    }

    public void draw() {
        GL30.glBindVertexArray(vao);
        GL11.glDrawElements(GL11.GL_TRIANGLES, indexCount, GL12.GL_UNSIGNED_INT, 0L);
        GL30.glBindVertexArray(0);
    }

    public void dispose() {
        GL30.glDeleteVertexArrays(vao);
        GL15.glDeleteBuffers(vbo);
        GL15.glDeleteBuffers(ibo);
    }
}
