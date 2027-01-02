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

    public static final String UI_CONTROLS_FS = """
            #version 330 core
            // GL-панель Liquid Glass кнопок 3D. Все размеры/стиль приходят uniforms из метрик
            // (assets/stand_controls.properties); в шейдере нет захардкоженных размеров панели.
            // Сырой постер кадра (BGR, RGBA8) читается из uPost, вне uOuter отдаётся 1:1.
            // --- Новые/стилевые uniforms ---
            // uCapsuleRadius — радиус скругления капсулы (логические px, умножается на uScale);
            // uLensWidth — ширина зоны линзы у кромки; uLensShift — сдвиг линзы к центру;
            // uChromaShift — разведение R/B каналов хроматики; uEdgeFactor — доля линзы в смешивании;
            // uBorderWidth — ширина канта капсулы; uBorderStrength — сила канта;
            // uIconStroke — доля диаметра кнопки для штриха SDF-иконок;
            // uActiveRingInset — отступ активного кольца внутрь от радиуса кнопки;
            // uFocusRingOffset — отступ кольца фокуса наружу от радиуса кнопки.
            // uButtons[BUTTON_COUNT] — xy центра и физический радиус z кнопки; диаметр = 2 * z.
            // uHover/uPressed/uFocus — индексы кнопок (-1 нет); uRotating/uClockwise/uDocked — флаги 0/1.
            in vec2 vUv;
            out vec4 fragColor;
            const int BUTTON_COUNT = 4;
            const int BUTTON_TOGGLE = 0;
            const int BUTTON_LEFT = 1;
            const int BUTTON_RIGHT = 2;
            const int BUTTON_DOCK = 3;
            const int INDEX_START = 0;
            const int INDEX_STEP = 1;
            const int UNIFORM_TRUE = 1;
            const int UNIFORM_FALSE = 0;
            const float ZERO = 0.0;
            const float HALF = 0.5;
            const float ONE = 1.0;
            const float AA_MIN = 1e-3;
            const float GRAD_EPSILON = 1e-5;
            const float LENGTH_EPSILON = 1e-6;
            const float HASH_MUL_X = 12.9898;
            const float HASH_MUL_Y = 78.233;
            const float HASH_SCALE = 43758.5453;
            const float BLUR_AXIS_FACTOR = 0.55;
            const float BLUR_DIAG_FACTOR = 0.78;
            const float BLUR_DIAG_NORM = 0.70710678;
            const float BLUR_WEIGHT_CENTER = 0.18;
            const float BLUR_WEIGHT_AXIS = 0.12;
            const float BLUR_WEIGHT_DIAG = 0.065;
            const float BLUR_WEIGHT_OUTER = 0.02;
            const float GLASS_BOTTOM_START = 0.55;
            const float GLASS_BOTTOM_DARKEN = 0.18;
            const float GLASS_TOP_END = 0.45;
            const float GLASS_TOP_HIGHLIGHT = 0.10;
            const float GLASS_RIM_WIDTH = 2.2;
            const float GLASS_RIM_STRENGTH = 0.16;
            const float GLASS_NOISE_STRENGTH = 0.016;
            const float DIAMETER_FROM_RADIUS = 2.0;
            const float HOVER_TINT_MIN = 0.18;
            const float HOVER_TINT_MAX = 0.26;
            const float BUTTON_TOP_END = 0.5;
            const float BUTTON_TOP_HIGHLIGHT = 0.20;
            const float PRESSED_DARKEN = 0.86;
            const float BUTTON_BOTTOM_START = 0.5;
            const float BUTTON_BOTTOM_DARKEN = 0.13;
            const float RING_ALPHA_MIN = 0.58;
            const float RING_ALPHA_MAX = 0.88;
            const float BUTTON_RING_WIDTH = 1.3;
            const float BUTTON_RIM_WIDTH = 2.0;
            const float BUTTON_RIM_STRENGTH = 0.12;
            const float ACTIVE_RING_HALF_WIDTH = 0.5;
            const float ACTIVE_RING_STRENGTH = 0.55;
            const float FOCUS_RING_HALF_WIDTH = 0.6;
            const float FOCUS_RING_STRENGTH = 0.85;
            const float FOCUSED_THRESHOLD = 0.5;
            const float ICON_PAUSE_BAR_OFFSET_X = 4.0;
            const float ICON_PAUSE_BAR_HALF_WIDTH = 2.0;
            const float ICON_PAUSE_HALF_HEIGHT = 7.0;
            const float ICON_PLAY_LEFT_X = 4.5;
            const float ICON_PLAY_HALF_HEIGHT = 7.0;
            const float ICON_PLAY_RIGHT_X = 7.5;
            const float ICON_CHEVRON_TIP_X = 4.5;
            const float ICON_CHEVRON_EDGE_X = 3.5;
            const float ICON_CHEVRON_HALF_HEIGHT = 6.5;
            const float ICON_DOCK_FRAME_X = -9.0;
            const float ICON_DOCK_FRAME_Y = -7.0;
            const float ICON_DOCK_FRAME_WIDTH = 18.0;
            const float ICON_DOCK_FRAME_HEIGHT = 14.0;
            const float ICON_DOCK_FRAME_RADIUS = 2.5;
            const float ICON_DOCK_BAR_OFFSET_Y = -3.0;
            const float ICON_DOCK_BAR_HALF_WIDTH = 5.0;
            const float ICON_DOCK_BAR_HALF_HEIGHT = 0.9;
            const float ICON_DOCK_SLOT_OFFSET_Y = 2.5;
            const float ICON_DOCK_SLOT_HALF_WIDTH = 2.6;
            const float ICON_DOCK_SLOT_HALF_HEIGHT = 1.6;
            uniform sampler2D uPost;
            uniform vec2 uFrameSize;
            uniform vec4 uOuter;
            uniform vec4 uCapsule;
            uniform vec4 uButtons[BUTTON_COUNT];
            uniform vec4 uTint;
            uniform vec4 uAccent;
            uniform vec4 uBorder;
            uniform vec4 uIcon;
            uniform vec4 uShadow;
            uniform float uScale;
            uniform float uBlurRadius;
            uniform float uShadowRange;
            uniform float uShadowOffset;
            uniform float uCapsuleRadius;
            uniform float uLensWidth;
            uniform float uLensShift;
            uniform float uChromaShift;
            uniform float uEdgeFactor;
            uniform float uBorderWidth;
            uniform float uBorderStrength;
            uniform float uIconStroke;
            uniform float uActiveRingInset;
            uniform float uFocusRingOffset;
            uniform int uHover;
            uniform int uPressed;
            uniform int uFocus;
            uniform int uRotating;
            uniform int uClockwise;
            uniform int uDocked;
            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(HASH_MUL_X, HASH_MUL_Y))) * HASH_SCALE);
            }
            vec2 uvShiftPx(vec2 px) {
                return px / uFrameSize;
            }
            float sdRoundedBox(vec2 p, vec4 box, float r) {
                vec2 center = box.xy + box.zw * HALF;
                vec2 d = abs(p - center) - box.zw * HALF + r;
                return length(max(d, vec2(ZERO))) + min(max(d.x, d.y), ZERO) - r;
            }
            float sdBox(vec2 p, vec2 halfSize) {
                vec2 d = abs(p) - halfSize;
                return length(max(d, vec2(ZERO))) + min(max(d.x, d.y), ZERO);
            }
            float sdSegment(vec2 p, vec2 a, vec2 b) {
                vec2 pa = p - a;
                vec2 ba = b - a;
                float h = clamp(dot(pa, ba) / max(dot(ba, ba), LENGTH_EPSILON), ZERO, ONE);
                return length(pa - ba * h);
            }
            float sdTriangle(vec2 p, vec2 p0, vec2 p1, vec2 p2) {
                vec2 e0 = p1 - p0;
                vec2 e1 = p2 - p1;
                vec2 e2 = p0 - p2;
                vec2 v0 = p - p0;
                vec2 v1 = p - p1;
                vec2 v2 = p - p2;
                vec2 q0 = v0 - e0 * clamp(dot(v0, e0) / max(dot(e0, e0), LENGTH_EPSILON), ZERO, ONE);
                vec2 q1 = v1 - e1 * clamp(dot(v1, e1) / max(dot(e1, e1), LENGTH_EPSILON), ZERO, ONE);
                vec2 q2 = v2 - e2 * clamp(dot(v2, e2) / max(dot(e2, e2), LENGTH_EPSILON), ZERO, ONE);
                float s = sign(e0.x * e2.y - e0.y * e2.x);
                vec2 d = min(min(vec2(dot(q0, q0), s * (v0.x * e0.y - v0.y * e0.x)),
                        vec2(dot(q1, q1), s * (v1.x * e1.y - v1.y * e1.x))),
                        vec2(dot(q2, q2), s * (v2.x * e2.y - v2.y * e2.x)));
                return -sqrt(d.x) * sign(d.y);
            }
            float iconToggle(vec2 bp, float s, bool rotating) {
                if (rotating) {
                    return min(sdBox(bp - vec2(-ICON_PAUSE_BAR_OFFSET_X * s, ZERO),
                                    vec2(ICON_PAUSE_BAR_HALF_WIDTH * s, ICON_PAUSE_HALF_HEIGHT * s)),
                            sdBox(bp - vec2(ICON_PAUSE_BAR_OFFSET_X * s, ZERO),
                                    vec2(ICON_PAUSE_BAR_HALF_WIDTH * s, ICON_PAUSE_HALF_HEIGHT * s)));
                }
                return sdTriangle(bp, vec2(-ICON_PLAY_LEFT_X * s, -ICON_PLAY_HALF_HEIGHT * s),
                        vec2(-ICON_PLAY_LEFT_X * s, ICON_PLAY_HALF_HEIGHT * s),
                        vec2(ICON_PLAY_RIGHT_X * s, ZERO));
            }
            float iconChevron(vec2 bp, float s, bool right, float stroke) {
                float tx = right ? ICON_CHEVRON_TIP_X * s : -ICON_CHEVRON_TIP_X * s;
                float ex = right ? -ICON_CHEVRON_EDGE_X * s : ICON_CHEVRON_EDGE_X * s;
                vec2 tip = vec2(tx, ZERO);
                float d = min(sdSegment(bp, vec2(ex, -ICON_CHEVRON_HALF_HEIGHT * s), tip),
                        sdSegment(bp, tip, vec2(ex, ICON_CHEVRON_HALF_HEIGHT * s)));
                return d - stroke * HALF;
            }
            float iconDock(vec2 bp, float s, float stroke) {
                float halfStroke = stroke * HALF;
                float frame = abs(sdRoundedBox(bp, vec4(ICON_DOCK_FRAME_X * s, ICON_DOCK_FRAME_Y * s,
                        ICON_DOCK_FRAME_WIDTH * s, ICON_DOCK_FRAME_HEIGHT * s),
                        ICON_DOCK_FRAME_RADIUS * s)) - halfStroke;
                float bar = sdBox(bp - vec2(ZERO, ICON_DOCK_BAR_OFFSET_Y * s),
                        vec2(ICON_DOCK_BAR_HALF_WIDTH * s, ICON_DOCK_BAR_HALF_HEIGHT * s));
                float slot = sdBox(bp - vec2(ZERO, ICON_DOCK_SLOT_OFFSET_Y * s),
                        vec2(ICON_DOCK_SLOT_HALF_WIDTH * s, ICON_DOCK_SLOT_HALF_HEIGHT * s));
                return min(frame, min(bar, slot));
            }
            void main() {
                vec2 p = gl_FragCoord.xy;
                vec2 fw = fwidth(p);
                float aa = max(max(fw.x, fw.y), AA_MIN);
                vec2 uv = vUv;
                if (p.x < uOuter.x || p.y < uOuter.y
                        || p.x > uOuter.x + uOuter.z || p.y > uOuter.y + uOuter.w) {
                    fragColor = texture(uPost, uv);
                    return;
                }
                vec3 bg = texture(uPost, uv).bgr;
                float capRadius = uCapsuleRadius * uScale;
                float capSd = sdRoundedBox(p, uCapsule, capRadius);
                float capCov = ONE - smoothstep(-aa * HALF, aa * HALF, capSd);
                float edgeDist = -capSd;
                // 1. Мягкая тень капсулы со сдвигом вниз и затуханием к границе uOuter.
                float shadowSd = sdRoundedBox(p - vec2(ZERO, uShadowOffset), uCapsule, capRadius);
                float shadowMask = ONE - smoothstep(ZERO, uShadowRange, shadowSd);
                vec3 shadowed = mix(bg, uShadow.rgb, clamp(uShadow.a * shadowMask, ZERO, ONE));
                // 2. Backdrop blur: 13 тапов по сырому постеру (сумма весов 1.0).
                float r = uBlurRadius;
                vec2 axis = vec2(r * BLUR_AXIS_FACTOR, ZERO);
                vec2 diag = vec2(r * BLUR_DIAG_FACTOR * BLUR_DIAG_NORM, r * BLUR_DIAG_FACTOR * BLUR_DIAG_NORM);
                vec2 outer = vec2(r, ZERO);
                vec3 blur = texture(uPost, uv).bgr * BLUR_WEIGHT_CENTER;
                blur += texture(uPost, uv + uvShiftPx(axis)).bgr * BLUR_WEIGHT_AXIS;
                blur += texture(uPost, uv + uvShiftPx(-axis)).bgr * BLUR_WEIGHT_AXIS;
                blur += texture(uPost, uv + uvShiftPx(vec2(ZERO, axis.x))).bgr * BLUR_WEIGHT_AXIS;
                blur += texture(uPost, uv + uvShiftPx(vec2(ZERO, -axis.x))).bgr * BLUR_WEIGHT_AXIS;
                blur += texture(uPost, uv + uvShiftPx(diag)).bgr * BLUR_WEIGHT_DIAG;
                blur += texture(uPost, uv + uvShiftPx(vec2(-diag.x, diag.y))).bgr * BLUR_WEIGHT_DIAG;
                blur += texture(uPost, uv + uvShiftPx(vec2(diag.x, -diag.y))).bgr * BLUR_WEIGHT_DIAG;
                blur += texture(uPost, uv + uvShiftPx(-diag)).bgr * BLUR_WEIGHT_DIAG;
                blur += texture(uPost, uv + uvShiftPx(outer)).bgr * BLUR_WEIGHT_OUTER;
                blur += texture(uPost, uv + uvShiftPx(-outer)).bgr * BLUR_WEIGHT_OUTER;
                blur += texture(uPost, uv + uvShiftPx(vec2(ZERO, outer.x))).bgr * BLUR_WEIGHT_OUTER;
                blur += texture(uPost, uv + uvShiftPx(vec2(ZERO, -outer.x))).bgr * BLUR_WEIGHT_OUTER;
                // 3. Линза/хроматика кромки: сдвиг к центру и разведение R/B по нормали SDF.
                float eps = max(ONE, aa);
                vec2 grad = vec2(
                        sdRoundedBox(p + vec2(eps, ZERO), uCapsule, capRadius)
                                - sdRoundedBox(p - vec2(eps, ZERO), uCapsule, capRadius),
                        sdRoundedBox(p + vec2(ZERO, eps), uCapsule, capRadius)
                                - sdRoundedBox(p - vec2(ZERO, eps), uCapsule, capRadius));
                vec2 normal = length(grad) > GRAD_EPSILON ? normalize(grad) : vec2(ZERO, ONE);
                float edgeFactor = ONE - smoothstep(ZERO, uLensWidth * uScale, edgeDist);
                float lensShift = uLensShift * uScale * edgeFactor;
                float chroma = uChromaShift * uScale * edgeFactor * uEdgeFactor;
                vec2 baseShift = -normal * lensShift;
                vec3 lensCol;
                lensCol.r = texture(uPost, uv + uvShiftPx(baseShift + normal * chroma)).bgr.r;
                lensCol.g = texture(uPost, uv + uvShiftPx(baseShift)).bgr.g;
                lensCol.b = texture(uPost, uv + uvShiftPx(baseShift - normal * chroma)).bgr.b;
                vec3 backdrop = mix(blur, lensCol, clamp(edgeFactor * uEdgeFactor, ZERO, ONE));
                // 4. Стекло: тонировка, верхний блик, нижнее затемнение, rim, шум и кант.
                vec3 glass = mix(backdrop, uTint.rgb, uTint.a);
                float ty = clamp((p.y - uCapsule.y) / max(uCapsule.w, ONE), ZERO, ONE);
                glass *= ONE - smoothstep(GLASS_BOTTOM_START, ONE, ty) * GLASS_BOTTOM_DARKEN;
                glass += vec3((ONE - smoothstep(ZERO, GLASS_TOP_END, ty)) * GLASS_TOP_HIGHLIGHT);
                glass += vec3((ONE - smoothstep(ZERO, GLASS_RIM_WIDTH * uScale, edgeDist)) * GLASS_RIM_STRENGTH);
                glass += vec3((hash(p) - HALF) * GLASS_NOISE_STRENGTH);
                float borderMask = (ONE - smoothstep(ZERO, uBorderWidth * uScale, edgeDist)) * uBorderStrength;
                glass = mix(glass, uBorder.rgb, clamp(borderMask * uBorder.a, ZERO, ONE));
                // 5. Круглые кнопки: circle SDF + AA, состояния hover/press/active/focus, SDF-иконки.
                bool rotating = uRotating == UNIFORM_TRUE;
                bool clockwise = uClockwise == UNIFORM_TRUE;
                for (int i = INDEX_START; i < BUTTON_COUNT; i += INDEX_STEP) {
                    vec2 center = uButtons[i].xy;
                    float br = uButtons[i].z;
                    float stroke = uIconStroke * DIAMETER_FROM_RADIUS * br;
                    vec2 bp = p - center;
                    float bd = length(bp) - br;
                    float bCov = ONE - smoothstep(-aa * HALF, aa * HALF, bd);
                    float hovered = uHover == i ? ONE : ZERO;
                    float focused = uFocus == i ? ONE : ZERO;
                    bool activeDir = (i == BUTTON_LEFT && rotating && !clockwise)
                            || (i == BUTTON_RIGHT && rotating && clockwise);
                    bool activeDock = i == BUTTON_DOCK && uDocked == UNIFORM_FALSE;
                    bool activeButton = activeDir || activeDock;
                    vec3 btn = glass;
                    btn = mix(btn, vec3(ONE), mix(HOVER_TINT_MIN, HOVER_TINT_MAX, hovered));
                    float tyB = clamp((bp.y + br) / max(DIAMETER_FROM_RADIUS * br, ONE), ZERO, ONE);
                    btn += vec3((ONE - smoothstep(ZERO, BUTTON_TOP_END, tyB)) * BUTTON_TOP_HIGHLIGHT);
                    if (uPressed == i && uHover == i) {
                        btn *= PRESSED_DARKEN;
                    }
                    btn *= ONE - smoothstep(BUTTON_BOTTOM_START, ONE, tyB) * BUTTON_BOTTOM_DARKEN;
                    float ringAlpha = mix(RING_ALPHA_MIN, RING_ALPHA_MAX, hovered);
                    btn = mix(btn, vec3(ONE),
                            (ONE - smoothstep(ZERO, BUTTON_RING_WIDTH * uScale, -bd)) * ringAlpha);
                    btn += vec3((ONE - smoothstep(ZERO, BUTTON_RIM_WIDTH * uScale, -bd)) * BUTTON_RIM_STRENGTH);
                    float iconSd;
                    if (i == BUTTON_TOGGLE) {
                        iconSd = iconToggle(bp, uScale, rotating);
                    } else if (i == BUTTON_LEFT) {
                        iconSd = iconChevron(bp, uScale, false, stroke);
                    } else if (i == BUTTON_RIGHT) {
                        iconSd = iconChevron(bp, uScale, true, stroke);
                    } else {
                        iconSd = iconDock(bp, uScale, stroke);
                    }
                    float iconCov = ONE - smoothstep(-aa * HALF, aa * HALF, iconSd);
                    vec3 iconColor = activeButton ? uAccent.rgb : uIcon.rgb;
                    float iconAlpha = activeButton ? uAccent.a : uIcon.a;
                    btn = mix(btn, iconColor, clamp(iconCov * iconAlpha, ZERO, ONE));
                    if ((i == BUTTON_TOGGLE && rotating) || activeButton) {
                        float ringRadius = br - uActiveRingInset * uScale;
                        float ringSd = abs(length(bp) - ringRadius) - ACTIVE_RING_HALF_WIDTH * uScale;
                        float accentMask = (ONE - smoothstep(-aa * HALF, aa * HALF, ringSd))
                                * ACTIVE_RING_STRENGTH;
                        btn = mix(btn, uAccent.rgb, clamp(accentMask * uAccent.a, ZERO, ONE));
                    }
                    glass = mix(glass, btn, bCov);
                    if (focused > FOCUSED_THRESHOLD) {
                        float focusRadius = br + uFocusRingOffset * uScale;
                        float focusSd = abs(length(bp) - focusRadius) - FOCUS_RING_HALF_WIDTH * uScale;
                        float focusMask = (ONE - smoothstep(-aa * HALF, aa * HALF, focusSd))
                                * FOCUS_RING_STRENGTH;
                        glass = mix(glass, uAccent.rgb, clamp(focusMask * uAccent.a, ZERO, ONE));
                    }
                }
                // 6. Композит: тень/стекло с AA; вывод в BGR (как postTex), альфа 1.
                vec3 col = mix(shadowed, glass, capCov);
                fragColor = vec4(col.b, col.g, col.r, ONE);
            }
            """;
}
