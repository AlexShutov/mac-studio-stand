package ru.macstudio.colorpicker.presentation.render;

import java.util.HashMap;
import java.util.Map;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/** Скомпилированная пара шейдеров и кэш uniform-локаций. */
public final class StandProgram {
    private final int id;
    private final Map<String, Integer> uniforms = new HashMap<>();

    public StandProgram(String vertexSource, String fragmentSource) {
        int vertex = compile(GL20.GL_VERTEX_SHADER, vertexSource);
        int fragment = compile(GL20.GL_FRAGMENT_SHADER, fragmentSource);
        id = GL20.glCreateProgram();
        GL20.glAttachShader(id, vertex);
        GL20.glAttachShader(id, fragment);
        GL20.glLinkProgram(id);
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        if (GL20.glGetProgrami(id, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("Shader link failed: " + GL20.glGetProgramInfoLog(id));
        }
    }

    public void use() {
        GL20.glUseProgram(id);
    }

    public void set(String name, float value) {
        GL20.glUniform1f(uniform(name), value);
    }

    public void set(String name, float first, float second) {
        GL20.glUniform2f(uniform(name), first, second);
    }

    public void set(String name, float first, float second, float third) {
        GL20.glUniform3f(uniform(name), first, second, third);
    }

    public void set(String name, float first, float second, float third, float fourth) {
        GL20.glUniform4f(uniform(name), first, second, third, fourth);
    }

    public void set(String name, int value) {
        GL20.glUniform1i(uniform(name), value);
    }

    /** Массив vec3: length/3 элементов. */
    public void setVec3Array(String name, float[] values) {
        GL20.glUniform3fv(uniform(name), values);
    }

    /** Массив vec4: length/4 элементов. */
    public void setVec4Array(String name, float[] values) {
        GL20.glUniform4fv(uniform(name), values);
    }

    public void setMat4(String name, float[] columnMajor) {
        GL20.glUniformMatrix4fv(uniform(name), false, columnMajor);
    }

    public void dispose() {
        GL20.glDeleteProgram(id);
    }

    private int uniform(String name) {
        Integer cached = uniforms.get(name);
        if (cached == null) {
            cached = GL20.glGetUniformLocation(id, name);
            uniforms.put(name, cached);
        }
        return cached;
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException("Shader compile failed: " + log);
        }
        return shader;
    }
}
