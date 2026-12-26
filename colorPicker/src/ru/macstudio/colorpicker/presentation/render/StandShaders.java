package ru.macstudio.colorpicker.presentation.render;

/** GLSL-шейдеры конвейера: тень, сцена (HDR), ID-проход, bloom, композит. Первая строка каждого — #version 330 core. */
public final class StandShaders {
    private StandShaders() {
    }

    public static final String FULLSCREEN_VS = """
            #version 330 core
            out vec2 vUv;
            void main() {
                vec2 p = vec2((gl_VertexID == 1) ? 3.0 : -1.0, (gl_VertexID == 2) ? 3.0 : -1.0);
                vUv = p * 0.5 + 0.5;
                gl_Position = vec4(p, 0.0, 1.0);
            }
            """;

    public static final String SCENE_VS = """
            #version 330 core
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in float aId;
            uniform mat4 uViewProj;
            uniform mat4 uLightMat;
            out vec3 vNormal;
            out vec3 vWorld;
            out float vId;
            out vec4 vShadow;
            void main() {
                vWorld = aPos;
                vNormal = aNormal;
                vId = aId;
                vShadow = uLightMat * vec4(aPos, 1.0);
                gl_Position = uViewProj * vec4(aPos, 1.0);
            }
            """;

    public static final String SCENE_FS = """
            #version 330 core
            in vec3 vNormal;
            in vec3 vWorld;
            in float vId;
            in vec4 vShadow;
            out vec4 fragColor;
            uniform vec3 uEye;
            uniform vec3 uLightDir;
            uniform sampler2DShadow uShadow;
            uniform vec3 uEmissive[50];
            const float PI = 3.14159265;
            const vec3 BASE = vec3(0.105, 0.112, 0.135);
            float hash3(vec3 p) {
                return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453);
            }
            vec3 softbox(vec3 d, vec3 dir, float soft) {
                return vec3(smoothstep(1.0 - soft, 1.0 - soft + 0.05, dot(d, dir)));
            }
            vec3 envColor(vec3 d, float rough) {
                vec3 c = mix(vec3(0.010, 0.008, 0.014), vec3(0.040, 0.034, 0.055), smoothstep(-0.6, 0.1, d.y));
                c = mix(c, vec3(0.11, 0.12, 0.17), smoothstep(0.1, 1.0, d.y));
                float soft = 0.10 + rough * 0.45;
                c += softbox(d, normalize(vec3(0.55, 0.75, 0.55)), soft) * vec3(2.6, 2.5, 2.4);
                c += softbox(d, normalize(vec3(-0.75, 0.35, -0.45)), soft) * vec3(0.5, 0.65, 1.0) * 1.3;
                c += softbox(d, normalize(vec3(0.2, 0.25, -0.95)), soft) * vec3(0.55, 0.18, 0.8) * 1.4;
                return c;
            }
            float dggx(float nh, float a) {
                float a2 = a * a;
                float d = nh * nh * (a2 - 1.0) + 1.0;
                return a2 / (PI * d * d + 1e-6);
            }
            float vsmith(float nv, float nl, float a) {
                float k = a * 0.5;
                float gv = nv / (nv * (1.0 - k) + k);
                float gl = nl / (nl * (1.0 - k) + k);
                return gv * gl;
            }
            vec3 fschlick(float vh, vec3 f0) {
                return f0 + (1.0 - f0) * pow(1.0 - vh, 5.0);
            }
            vec3 shade(vec3 n, vec3 v, vec3 l, vec3 lc, float shadow, float rough) {
                vec3 h = normalize(v + l);
                float nv = max(dot(n, v), 1e-4);
                float nl = max(dot(n, l), 0.0);
                float nh = max(dot(n, h), 0.0);
                float vh = max(dot(v, h), 0.0);
                float a = rough * rough;
                vec3 spec = fschlick(vh, BASE) * (dggx(nh, a) * vsmith(nv, nl, a)) / (4.0 * nv * nl + 1e-5);
                vec3 diffuse = BASE * 0.10 / PI;
                return (diffuse + spec) * nl * lc * shadow;
            }
            void main() {
                int id = int(vId + 0.5);
                if (id >= 2) {
                    fragColor = vec4(uEmissive[id], 1.0);
                    return;
                }
                vec3 n = normalize(vNormal);
                vec3 v = normalize(uEye - vWorld);
                if (dot(n, v) < 0.0) {
                    n = -n;
                }
                vec3 l = normalize(uLightDir);
                vec3 sc = vShadow.xyz / vShadow.w * 0.5 + 0.5;
                float shadow = 1.0;
                if (sc.x > 0.0 && sc.x < 1.0 && sc.y > 0.0 && sc.y < 1.0) {
                    float bias = 0.0012 + 0.0035 * (1.0 - max(dot(n, l), 0.0));
                    shadow = texture(uShadow, vec3(sc.xy, sc.z - bias));
                }
                float rough = clamp(0.36 + 0.02 * (hash3(floor(vWorld)) - 0.5), 0.25, 0.6);
                vec3 color = shade(n, v, l, vec3(3.0, 2.9, 2.8), shadow, rough);
                color += shade(n, v, normalize(v * 0.8 + vec3(0.0, 0.6, 0.0)), vec3(0.35, 0.45, 0.70), 1.0, rough);
                color += shade(n, v, normalize(-v + vec3(0.0, 0.25, 0.0)), vec3(0.0108, 0.0042, 0.0132), 1.0, rough);
                vec3 r = reflect(-v, n);
                vec3 env = envColor(r, rough) * fschlick(max(dot(n, v), 0.0), BASE);
                env += envColor(n, 1.0) * BASE * 0.6;
                fragColor = vec4(color + env * 0.16, 0.5);
            }
            """;

    public static final String SHADOW_VS = """
            #version 330 core
            layout(location = 0) in vec3 aPos;
            uniform mat4 uLightMat;
            void main() {
                gl_Position = uLightMat * vec4(aPos, 1.0);
            }
            """;

    public static final String SHADOW_FS = """
            #version 330 core
            void main() {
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

    public static final String PREFILTER_FS = """
            #version 330 core
            in vec2 vUv;
            out vec4 fragColor;
            uniform sampler2D uScene;
            uniform float uGlow;
            void main() {
                vec4 c = texture(uScene, vUv);
                float weight = clamp((c.a - 0.5) * 2.0, 0.0, 1.0);
                float m = max(c.r, max(c.g, c.b));
                vec3 hue = (m > 1e-5) ? c.rgb / m : vec3(0.0);
                fragColor = vec4(hue * weight * uGlow, 1.0);
            }
            """;

    public static final String COPY_FS = """
            #version 330 core
            in vec2 vUv;
            out vec4 fragColor;
            uniform sampler2D uTex;
            void main() {
                fragColor = vec4(texture(uTex, vUv).rgb, 1.0);
            }
            """;

    public static final String BLUR_FS = """
            #version 330 core
            in vec2 vUv;
            out vec4 fragColor;
            uniform sampler2D uTex;
            uniform vec2 uDir;
            void main() {
                vec3 c = texture(uTex, vUv).rgb * 0.2270270;
                c += (texture(uTex, vUv + uDir * 1.0).rgb + texture(uTex, vUv - uDir * 1.0).rgb) * 0.1945946;
                c += (texture(uTex, vUv + uDir * 2.0).rgb + texture(uTex, vUv - uDir * 2.0).rgb) * 0.1216216;
                c += (texture(uTex, vUv + uDir * 3.0).rgb + texture(uTex, vUv - uDir * 3.0).rgb) * 0.0540540;
                c += (texture(uTex, vUv + uDir * 4.0).rgb + texture(uTex, vUv - uDir * 4.0).rgb) * 0.0162162;
                fragColor = vec4(c, 1.0);
            }
            """;

    public static final String COMPOSITE_FS = """
            #version 330 core
            in vec2 vUv;
            out vec4 fragColor;
            uniform sampler2D uScene;
            uniform sampler2D uBloomA;
            uniform sampler2D uBloomB;
            uniform vec2 uResolution;
            vec3 aces(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }
            vec3 toSrgb(vec3 c) {
                vec3 lo = c * 12.92;
                vec3 hi = 1.055 * pow(max(c, vec3(0.0)), vec3(1.0 / 2.4)) - 0.055;
                return mix(hi, lo, step(c, vec3(0.0031308)));
            }
            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
            }
            void main() {
                vec2 suv = vec2(vUv.x, 1.0 - vUv.y);
                vec4 sc = texture(uScene, suv);
                vec3 bloom = texture(uBloomA, suv).rgb + texture(uBloomB, suv).rgb;
                float emissiveWeight = clamp((sc.a - 0.5) * 2.0, 0.0, 1.0);
                float objectWeight = smoothstep(0.0, 0.5, sc.a);
                vec3 hdr = sc.rgb + bloom * (1.0 - emissiveWeight);
                vec3 object = toSrgb(aces(hdr));
                vec2 q = vUv * 2.0 - 1.0;
                q.x *= uResolution.x / uResolution.y;
                float r = length(q);
                vec3 bg = mix(vec3(0.070, 0.050, 0.100), vec3(0.012, 0.008, 0.020), smoothstep(0.0, 1.7, r));
                bg += vec3(0.10, 0.035, 0.12) * exp(-r * r * 1.3);
                vec3 col = mix(bg, object, objectWeight);
                col += toSrgb(aces(bloom)) * (1.0 - objectWeight) * 0.85;
                col *= 1.0 - 0.32 * smoothstep(0.7, 1.9, r);
                col += (hash(gl_FragCoord.xy) - 0.5) / 255.0;
                col = clamp(col, 0.0, 1.0);
                fragColor = vec4(col.b, col.g, col.r, 1.0);
            }
            """;
}
