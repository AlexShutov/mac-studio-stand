package ru.macstudio.colorpicker.presentation.render;

/** GLSL-шейдеры. Версия 0 (T0): плоская заливка, без теней и свечения. В T2 файл заменяется целиком. */
public final class StandShaders {
    private StandShaders() {
    }

    public static final String SCENE_VS = """
            #version 330 core
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in float aId;
            uniform mat4 uViewProj;
            out vec3 vNormal;
            out vec3 vWorld;
            out float vId;
            void main() {
                vWorld = aPos;
                vNormal = aNormal;
                vId = aId;
                gl_Position = uViewProj * vec4(aPos, 1.0);
            }
            """;

    public static final String SCENE_FS = """
            #version 330 core
            in vec3 vNormal;
            in vec3 vWorld;
            in float vId;
            out vec4 fragColor;
            uniform vec3 uEye;
            uniform vec3 uLightDir;
            void main() {
                vec3 color;
                if (vId >= 1.5) {
                    color = vId < 45.5 ? vec3(0.85, 0.10, 0.12) : vec3(0.15, 0.80, 0.25);
                } else {
                    vec3 n = normalize(vNormal);
                    vec3 v = normalize(uEye - vWorld);
                    if (dot(n, v) < 0.0) {
                        n = -n;
                    }
                    float d = max(dot(n, normalize(uLightDir)), 0.0);
                    color = vec3(0.20, 0.22, 0.27) * (0.25 + 0.75 * d);
                }
                fragColor = vec4(color.b, color.g, color.r, 1.0);
            }
            """;

    public static final String ID_VS = """
            #version 330 core
            layout(location = 0) in vec3 aPos;
            layout(location = 2) in float aId;
            uniform mat4 uViewProj;
            flat out float vId;
            void main() {
                vId = aId;
                gl_Position = uViewProj * vec4(aPos, 1.0);
            }
            """;

    public static final String ID_FS = """
            #version 330 core
            flat in float vId;
            out vec4 fragColor;
            void main() {
                fragColor = vec4(vId / 255.0, 0.0, 0.0, 1.0);
            }
            """;
}
