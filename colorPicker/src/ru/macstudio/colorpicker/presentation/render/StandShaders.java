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
            uniform vec3 uEmissive[64];
            uniform vec3 uWindowLed[44];
            uniform vec3 uSignLed[96];
            uniform sampler2D uRibbonTex;
            uniform vec4 uSignStart;
            uniform vec4 uSignCount;
            uniform float uHasLighting;
            uniform float uHasRibbon;
            uniform float uRibbonY;
            uniform vec3 uMetalBase;
            uniform vec3 uFootAlbedo;
            uniform vec3 uGraphiteAlbedo;
            uniform vec3 uGraphiteF0;
            uniform vec3 uTableAlbedo;
            uniform vec3 uTableF0;
            uniform vec3 uKeyLightColor;
            uniform vec3 uFillLightColor;
            uniform vec3 uRimLightColor;
            uniform vec3 uEnvLow;
            uniform vec3 uEnvMid;
            uniform vec3 uEnvHigh;
            uniform vec3 uSoftboxKey;
            uniform vec3 uSoftboxFill;
            uniform vec3 uSoftboxRim;
            const float PI = 3.14159265;
            const float WINDOW_A = 0.3;
            const float WINDOW_SIGMA = 25.0;
            const float SIGN_A = 0.35;
            const float SIGN_SIGMA = 6.0;
            const float SIGN_HOT = 0.15;
            const float Z_WINDOW = 4.0;
            const float Z_SIGN = 2.1;
            const int RIBBON_SEGMENTS = 96;
            const float GLASS_REFL = 0.004;
            const float GLASS_HAZE = 0.0022;
            const float BACKING_GAIN = 0.32;
            const float RIBBON_POWER = 15.0;
            const float RIBBON_DIFFUSE = 0.35;
            const float TABLE_RING = 1.5;
            const float TABLE_FADE0 = 300.0;
            float hash3(vec3 p) {
                return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453);
            }
            vec3 softbox(vec3 d, vec3 dir, float soft) {
                return vec3(smoothstep(1.0 - soft, 1.0 - soft + 0.05, dot(d, dir)));
            }
            vec3 envColor(vec3 d, float rough) {
                vec3 c = mix(uEnvLow, uEnvMid, smoothstep(-0.6, 0.1, d.y));
                c = mix(c, uEnvHigh, smoothstep(0.1, 1.0, d.y));
                float soft = 0.10 + rough * 0.45;
                c += softbox(d, normalize(vec3(0.55, 0.75, 0.55)), soft) * uSoftboxKey;
                c += softbox(d, normalize(vec3(-0.75, 0.35, -0.45)), soft) * uSoftboxFill * 1.3;
                c += softbox(d, normalize(vec3(0.2, 0.25, -0.95)), soft) * uSoftboxRim * 1.4;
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
            vec3 shadePhysical(vec3 n, vec3 v, vec3 l, vec3 lc, float shadow, vec3 albedo, vec3 f0, float rough) {
                vec3 h = normalize(v + l);
                float nv = max(dot(n, v), 1e-4);
                float nl = max(dot(n, l), 0.0);
                float nh = max(dot(n, h), 0.0);
                float vh = max(dot(v, h), 0.0);
                float a = rough * rough;
                vec3 spec = fschlick(vh, f0) * (dggx(nh, a) * vsmith(nv, nl, a)) / (4.0 * nv * nl + 1e-5);
                vec3 diffuse = albedo / PI;
                return (diffuse + spec) * nl * lc * shadow;
            }
            float shadowFactor(vec3 n, vec3 l) {
                vec3 sc = vShadow.xyz / vShadow.w * 0.5 + 0.5;
                float shadow = 1.0;
                if (sc.x > 0.0 && sc.x < 1.0 && sc.y > 0.0 && sc.y < 1.0) {
                    float bias = 0.0012 + 0.0035 * (1.0 - max(dot(n, l), 0.0));
                    shadow = texture(uShadow, vec3(sc.xy, sc.z - bias));
                }
                return shadow;
            }
            float ledKernel(vec3 led, float zk, vec3 p, vec3 ng, float aNarrow, float sigmaWide) {
                vec3 d = p - led;
                float r2 = dot(d, d);
                float zperp = dot(d, ng);
                float d2 = max(0.0, r2 - zperp * zperp);
                float zz = zk * zk;
                float narrow = (zk * zz) / pow(d2 + zz, 1.5);
                float wide = exp(-d2 / (2.0 * sigmaWide * sigmaWide));
                return aNarrow * narrow + (1.0 - aNarrow) * wide;
            }
            // Физическая модель нижней подсветки по схеме пользователя: светодиодная лента на круговом
            // креплении со скосом 45° (r≈135, y=13 — глубина 1 см от наружной кожи, высота 2 см от низа)
            // светит вниз-наружу в щель забора воздуха. Лента непрерывная: интегрируем по всем 96 станциям
            // контура из текстуры (точка и наружная нормаль интерполируются вдоль сегмента).
            // Щель — параллельные смещения контура: внутренняя кожа +5 мм от ленты на y=10 и губка основания
            // +10 мм на y=0. Смещение луча считаем ПО НОРМАЛИ к контуру (а не по радиусу от оси), поэтому
            // кольцо на столе — ровная проекция щели по всему периметру без вееров и кругов на углах.
            // Затухание обратно-квадратное, конус cos² от нормали+вниз.
            // Внутри полости под лентой (nd < ~5 мм, внутренний контур кожи) та же лента светит вниз
            // в полость без апертуры щели: нижняя полусфера от тех же 96 точечных станций освещает
            // часть внутреннего дна (y≈0), видимую через щель; снаружи (nd ≥ ~5 мм) — прежний луч через щель.
            vec3 ribbonLight(vec3 p, vec3 n) {
                if (p.y > 10.0) {
                    return vec3(0.0);
                }
                vec2 ph = p.xz;
                float ys = uRibbonY;
                float drop = ys - p.y;
                if (drop <= 1e-4) {
                    return vec3(0.0);
                }
                float fTop = clamp((ys - 10.0) / drop, 0.0, 1.0);
                float fBot = clamp(ys / drop, 0.0, 1.0);
                vec3 sum = vec3(0.0);
                for (int i = 0; i < RIBBON_SEGMENTS; i++) {
                    vec4 a = texelFetch(uRibbonTex, ivec2(i, 0), 0);
                    vec4 b = texelFetch(uRibbonTex, ivec2((i + 1) % RIBBON_SEGMENTS, 0), 0);
                    vec2 ab = b.xy - a.xy;
                    float t = clamp(dot(ph - a.xy, ab) / max(dot(ab, ab), 1e-6), 0.0, 1.0);
                    vec2 qh = a.xy + ab * t;
                    vec2 nn = normalize(mix(a.zw, b.zw, t));
                    float nd = dot(ph - qh, nn);
                    float wTop = 1.0 - smoothstep(5.25, 6.25, nd * fTop);
                    float wBot = p.y < 0.0 ? smoothstep(8.75, 9.75, nd * fBot) : 1.0;
                    float split = smoothstep(4.5, 5.5, nd);
                    float wOut = wTop * wBot * split;
                    float wIn = p.y > -1.0 ? 1.0 - split : 0.0;
                    if (wOut <= 0.0 && wIn <= 0.0) {
                        continue;
                    }
                    vec3 q = vec3(qh.x, ys, qh.y);
                    vec3 dvec = p - q;
                    float dist2 = dot(dvec, dvec);
                    vec3 dir = dvec * inversesqrt(dist2 + 1e-8);
                    vec3 stationDir = normalize(vec3(nn.x, -1.0, nn.y));
                    float c = max(dot(stationDir, dir), 0.0);
                    float emitOut = c * c;
                    float emitIn = max(-dir.y, 0.0);
                    float surf = max(dot(n, -dir), 0.0);
                    float att = 350.0 / (dist2 + 350.0);
                    sum += vec3((wOut * emitOut + wIn * emitIn) * surf * att);
                }
                return sum * (RIBBON_POWER / float(RIBBON_SEGMENTS)) * uEmissive[60];
            }
            vec3 glassComposite(vec3 glow, vec3 n, vec3 v, vec3 nvDir) {
                float nv = clamp(dot(nvDir, v), 1e-4, 1.0);
                float fres = 0.04 + 0.96 * pow(1.0 - nv, 5.0);
                vec3 refl = envColor(reflect(-v, nvDir), 0.26) * fres * GLASS_REFL;
                float edge = smoothstep(0.55, 0.10, nv);
                vec3 body = mix(glow, vec3(dot(glow, vec3(0.3333))), 0.08 * edge);
                vec3 haze = glow * GLASS_HAZE * (0.15 + 3.0 * edge);
                return body + haze + refl;
            }
            void main() {
                int id = int(vId + 0.5);
                vec3 ng = normalize(vNormal);
                vec3 v = normalize(uEye - vWorld);
                vec3 nvDir = dot(ng, v) < 0.0 ? -ng : ng;
                vec3 radial = normalize(vec3(vWorld.x, 0.0, vWorld.z) + vec3(1e-4, 0.0, 0.0));
                if (id == 62) {
                    fragColor = vec4(uEmissive[60], 1.0);
                    return;
                }
                if (id == 63) {
                    float r = length(vWorld.xz);
                    float alpha = 1.0 - smoothstep(TABLE_FADE0, 360.0, r);
                    vec3 n = vec3(0.0, 1.0, 0.0);
                    vec3 l = normalize(uLightDir);
                    float sh = shadowFactor(n, l);
                    vec3 albedo = uTableAlbedo;
                    vec3 base = shadePhysical(n, v, l, uKeyLightColor, sh, albedo, uTableF0, 0.62);
                    base += shadePhysical(n, v, normalize(v * 0.8 + vec3(0.0, 0.6, 0.0)),
                            uFillLightColor, 1.0, albedo, uTableF0, 0.62);
                    vec3 ring = uHasRibbon > 0.5 ? ribbonLight(vWorld, n) * TABLE_RING : vec3(0.0);
                    fragColor = vec4(base + ring, alpha);
                    return;
                }
                if (id >= 2 && id <= 49) {
                    vec3 glow = vec3(0.0);
                    if (uHasLighting > 0.5) {
                        if (id <= 45) {
                            int wi = id - 2;
                            glow = ledKernel(uWindowLed[wi], Z_WINDOW, vWorld, ng, WINDOW_A, WINDOW_SIGMA)
                                    * uEmissive[id];
                        } else {
                            int s = id - 46;
                            vec3 fn = s == 0 ? vec3(1.0, 0.0, 0.0)
                                    : s == 1 ? vec3(0.0, 0.0, 1.0)
                                    : s == 2 ? vec3(-1.0, 0.0, 0.0)
                                    : vec3(0.0, 0.0, -1.0);
                            int start = int(uSignStart[s] + 0.5);
                            int end = start + int(uSignCount[s] + 0.5);
                            float field = 0.0;
                            float narrowSum = 0.0;
                            float zzSign = Z_SIGN * Z_SIGN;
                            for (int i = start; i < end; i++) {
                                vec3 d = vWorld - uSignLed[i];
                                float r2 = dot(d, d);
                                float zp = dot(d, fn);
                                float d2 = max(0.0, r2 - zp * zp);
                                float narrow = (Z_SIGN * zzSign) / pow(d2 + zzSign, 1.5);
                                float wide = exp(-d2 / (2.0 * SIGN_SIGMA * SIGN_SIGMA));
                                field += SIGN_A * narrow + (1.0 - SIGN_A) * wide;
                                narrowSum += narrow;
                            }
                            glow = field * uEmissive[id];
                            // Мутный PETG: свет рассеян по глифу без тёмных провалов, а у самих RGB-LED
                            // остаются мягкие точки ТОГО ЖЕ цвета слота (локальный пересвет узкого ядра).
                            float hot = smoothstep(0.15, 0.70, narrowSum);
                            glow += uEmissive[id] * (SIGN_HOT * hot);
                        }
                    } else {
                        glow = uEmissive[id];
                    }
                    fragColor = vec4(glassComposite(glow, ng, v, nvDir), 1.0);
                    return;
                }
                if (id >= 52 && id <= 55) {
                    vec3 sum = vec3(0.0);
                    if (uHasLighting > 0.5) {
                        int corner = id - 52;
                        for (int k = 0; k < 11; k++) {
                            int idx = corner * 11 + k;
                            float f = ledKernel(uWindowLed[idx], Z_WINDOW, vWorld, ng, WINDOW_A, WINDOW_SIGMA);
                            sum += f * uEmissive[2 + idx];
                        }
                        sum *= BACKING_GAIN;
                    }
                    fragColor = vec4(sum, 1.0);
                    return;
                }
                vec3 l = normalize(uLightDir);
                float shadow = shadowFactor(nvDir, l);
                float grain = hash3(floor(vWorld));
                if (id == 51) {
                    float rough = clamp(0.56 + 0.02 * (grain - 0.5), 0.45, 0.70);
                    vec3 footF0 = vec3(0.04);
                    vec3 color = shadePhysical(nvDir, v, l, uKeyLightColor, shadow,
                            uFootAlbedo, footF0, rough);
                    color += shadePhysical(nvDir, v, normalize(v * 0.8 + vec3(0.0, 0.6, 0.0)),
                            uFillLightColor, 1.0, uFootAlbedo, footF0, rough);
                    color += shadePhysical(nvDir, v, normalize(-v + vec3(0.0, 0.25, 0.0)),
                            uRimLightColor, 1.0, uFootAlbedo, footF0, rough);
                    vec3 env = envColor(reflect(-v, nvDir), rough) * fschlick(max(dot(nvDir, v), 0.0), footF0);
                    env += envColor(nvDir, 1.0) * uFootAlbedo * 0.55;
                    color += env * 0.10;
                    color += uFootAlbedo * (uEnvMid * 0.8 + uSoftboxKey * 0.20)
                            * mix(0.55, 1.0, max(-nvDir.y, 0.0));
                    if (uHasRibbon > 0.5) {
                        color += ribbonLight(vWorld, nvDir) * uFootAlbedo * RIBBON_DIFFUSE * 0.35;
                    }
                    fragColor = vec4(color, 1.0);
                    return;
                }
                if (id == 50) {
                    float rough = clamp(0.36 + 0.02 * (grain - 0.5), 0.25, 0.6);
                    vec3 color = shadePhysical(nvDir, v, l, uKeyLightColor, shadow,
                            uMetalBase * 0.10, uMetalBase, rough);
                    color += shadePhysical(nvDir, v, normalize(v * 0.8 + vec3(0.0, 0.6, 0.0)),
                            uFillLightColor, 1.0, uMetalBase * 0.10, uMetalBase, rough);
                    color += shadePhysical(nvDir, v, normalize(-v + vec3(0.0, 0.25, 0.0)),
                            uRimLightColor, 1.0, uMetalBase * 0.10, uMetalBase, rough);
                    vec3 env = envColor(reflect(-v, nvDir), rough) * fschlick(max(dot(nvDir, v), 0.0), uMetalBase);
                    env += envColor(nvDir, 1.0) * uMetalBase * 0.6;
                    color += env * 0.16;
                    if (uHasRibbon > 0.5 && vWorld.y > -1.0 && vWorld.y < 115.0) {
                        color += ribbonLight(vWorld, nvDir) * uMetalBase * RIBBON_DIFFUSE;
                    }
                    fragColor = vec4(color, 1.0);
                    return;
                }
                float rough = clamp(0.48 + 0.02 * (grain - 0.5), 0.38, 0.60);
                vec3 color = shadePhysical(nvDir, v, l, uKeyLightColor, shadow,
                        uGraphiteAlbedo, uGraphiteF0, rough);
                color += shadePhysical(nvDir, v, normalize(v * 0.8 + vec3(0.0, 0.6, 0.0)),
                        uFillLightColor, 1.0, uGraphiteAlbedo, uGraphiteF0, rough);
                color += shadePhysical(nvDir, v, normalize(-v + vec3(0.0, 0.25, 0.0)),
                        uRimLightColor, 1.0, uGraphiteAlbedo, uGraphiteF0, rough);
                vec3 env = envColor(reflect(-v, nvDir), rough) * fschlick(max(dot(nvDir, v), 0.0), uGraphiteF0);
                env += envColor(nvDir, 1.0) * uGraphiteAlbedo * 0.35;
                color += env * 0.10;
                float outward = dot(ng, radial);
                if (uHasRibbon > 0.5 && (outward < 0.35 || ng.y < -0.5)) {
                    color += ribbonLight(vWorld, ng) * uGraphiteAlbedo * RIBBON_DIFFUSE;
                }
                fragColor = vec4(color, 1.0);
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
                vec3 c = texture(uScene, vUv).rgb;
                float m = max(c.r, max(c.g, c.b));
                float knee = smoothstep(1.0, 1.8, m);
                vec3 hue = (m > 1e-5) ? c / m : vec3(0.0);
                fragColor = vec4(hue * knee * uGlow, 1.0);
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
            uniform float uBloomStrength;
            uniform vec3 uBgInner;
            uniform vec3 uBgOuter;
            uniform vec3 uBgGlow;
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
                float coverage = clamp(sc.a, 0.0, 1.0);
                vec3 hdr = sc.rgb + bloom * uBloomStrength;
                vec3 object = toSrgb(aces(hdr));
                vec2 q = vUv * 2.0 - 1.0;
                q.x *= uResolution.x / uResolution.y;
                float r = length(q);
                vec3 bg = mix(uBgInner, uBgOuter, smoothstep(0.0, 1.7, r));
                bg += uBgGlow * exp(-r * r * 1.3);
                vec3 col = mix(bg, object, coverage);
                col += toSrgb(aces(bloom * uBloomStrength)) * (1.0 - coverage) * 0.45;
                col *= 1.0 - 0.32 * smoothstep(0.7, 1.9, r);
                col += (hash(gl_FragCoord.xy) - 0.5) / 255.0;
                col = clamp(col, 0.0, 1.0);
                fragColor = vec4(col.b, col.g, col.r, 1.0);
            }
            """;
}
