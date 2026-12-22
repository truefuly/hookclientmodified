// Totem pop effects (TotemFx). vAux.x = part, vAux.y = per-part value. Premultiplied output (ONE, ONE_MINUS_SRC_ALPHA).
in vec2 vUV;
in vec4 vColor;
in vec2 vAux;
out vec4 fragColor;


const float PI = 3.14159265, TAU = 6.2831853;
float hash11(float p) { p = fract(p * 0.1031); p *= p + 33.33; p *= p + p; return fract(p); }
float hash12(vec2 p) { vec3 p3 = fract(vec3(p.xyx) * 0.1031); p3 += dot(p3, p3.yzx + 33.33); return fract((p3.x + p3.y) * p3.z); }
float vnoise(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i), hash12(i + vec2(1, 0)), f.x), mix(hash12(i + vec2(0, 1)), hash12(i + vec2(1, 1)), f.x), f.y); }
vec3 hot(vec3 c, float k) { return mix(c, vec3(1.0), clamp(k, 0.0, 1.0)); }
vec4 emit(vec3 c, float i, float occl) { i = max(i, 0.0); return vec4(c * i, clamp(i * occl, 0.0, 1.0)); }

// one rune glyph in a cell (p in -1..1), id picks the strokes
float glyph(vec2 p, float id) {
    float d = 1e9;
    for (int i = 0; i < 4; i++) {
        float h = hash11(id * 7.31 + float(i) * 3.17);
        float h2 = hash11(id * 3.91 + float(i) * 5.73);
        vec2 a = vec2(floor(h * 3.0) - 1.0, floor(h2 * 3.0) - 1.0) * 0.62;
        vec2 b = vec2(floor(hash11(h * 91.7) * 3.0) - 1.0, floor(hash11(h2 * 53.1) * 3.0) - 1.0) * 0.62;
        if (distance(a, b) < 0.1) b = -a;
        vec2 pa = p - a, ba = b - a;
        float t = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-4), 0.0, 1.0);
        d = min(d, length(pa - ba * t));
    }
    return d;
}

void main() {
    int part = int(vAux.x + 0.5);
    float k = vAux.y;
    vec2 uv = vUV;
    vec3 c = vColor.rgb;
    float A = vColor.a;
    vec4 o = vec4(0.0);

    if (part == 0) {                        // glow: hot core + soft bloom + faint star flare
        float r = length(uv);
        vec2 a = abs(uv);
        float flare = exp(-a.y * 30.0) * exp(-a.x * 2.2) + exp(-a.x * 30.0) * exp(-a.y * 2.2);
        float I = exp(-r * r * 18.0) * 1.6 + exp(-r * r * 3.5) * 0.55 + flare * 0.3;
        o = emit(hot(c, 0.4 + 0.6 * exp(-r * r * 26.0)), I * smoothstep(1.0, 0.85, r), 0.25);
    } else if (part == 1) {                 // ring: k = progress, thins as it grows, with a soft inner wash
        float r = length(uv);
        float w = mix(0.16, 0.03, k);
        float x = (r - (1.0 - w * 1.4)) / w;
        float ringI = exp(-x * x);
        float wobble = 0.85 + 0.15 * vnoise(vec2(atan(uv.y, uv.x) * 6.0, uTime * 3.0));
        float inner = smoothstep(1.0, 0.2, r) * 0.18 * (1.0 - k);
        o = emit(hot(c, 0.45 * ringI), ringI * 1.25 * wobble + inner, 0.35);
        if (r > 1.0) o = vec4(0.0);
    } else if (part == 2) {                 // pillar: uv.x around, uv.y up; rising streaks, soft top
        float v = uv.y;
        float streak = vnoise(vec2(uv.x * 34.0, v * 3.0 - uTime * 2.6)) * 0.6 + vnoise(vec2(uv.x * 11.0 + 4.0, v * 1.3 - uTime * 1.4)) * 0.4;
        float prof = smoothstep(0.0, 0.08, v) * pow(1.0 - v, 1.6);
        float I = prof * (0.35 + 1.1 * streak * streak) * (0.8 + 0.4 * (1.0 - k));
        o = emit(hot(c, 0.3 * streak), I, 0.2);
    } else if (part == 3) {                 // ribbon: uv.x along (0 tail .. 1 head), uv.y across -1..1
        float y = uv.y;
        float core = exp(-y * y * 7.0);
        float along = smoothstep(0.0, 0.7, uv.x);
        float shimmer = 0.75 + 0.25 * sin(uv.x * 40.0 - uTime * 12.0);
        o = emit(hot(c, 0.55 * core * uv.x), core * along * 1.5 * shimmer, 0.35);
    } else if (part == 4) {                 // spark: four-point star
        float r = length(uv);
        vec2 a = abs(uv);
        float star = max(exp(-a.x * 9.0) * exp(-a.y * 1.6), exp(-a.y * 9.0) * exp(-a.x * 1.6));
        float I = exp(-r * r * 10.0) * 1.3 + star * 0.9;
        o = emit(hot(c, 0.5 * exp(-r * r * 20.0)), I * smoothstep(1.0, 0.7, r), 0.3);
    } else if (part == 5) {                 // rune circle: k = rotation time
        float r = length(uv);
        float ang = atan(uv.y, uv.x) + k * 0.6;
        float line = 0.0;
        // three concentric rings
        line += exp(-pow((r - 0.96) * 70.0, 2.0)) + exp(-pow((r - 0.70) * 80.0, 2.0)) * 0.9 + exp(-pow((r - 0.36) * 70.0, 2.0)) * 0.7;
        // glyph band between 0.72 and 0.94
        float cells = 18.0;
        float cell = floor(ang / TAU * cells);
        float fa = fract(ang / TAU * cells) * 2.0 - 1.0;
        float fr = (r - 0.83) / 0.09;
        if (abs(fr) < 1.0) {
            float g = glyph(vec2(fa * 1.2, fr * 1.1), cell + 11.0);
            line += smoothstep(0.16, 0.04, g) * 0.95;
        }
        // star polygon inside
        float ang2 = atan(uv.y, uv.x) - k * 0.9;
        for (int i = 0; i < 6; i++) {
            float a0 = ang2 + float(i) * TAU / 6.0;
            vec2 dir = vec2(cos(a0), sin(a0));
            float d = abs(dot(uv, vec2(-dir.y, dir.x)));
            float along = dot(uv, dir);
            line += exp(-pow(d * 90.0 - 0.0, 2.0)) * smoothstep(0.72, 0.3, abs(along)) * step(r, 0.71) * 0.55;
        }
        float fill = smoothstep(1.0, 0.0, r) * 0.08;
        float flick = 0.85 + 0.15 * sin(uTime * 9.0 + cell);
        o = emit(hot(c, 0.4 * line), line * 1.35 * flick + fill, 0.35);
        if (r > 1.0) o = vec4(0.0);
    } else if (part == 6) {                 // shard: a diamond with a hot edge
        float d = abs(uv.x) * 0.6 + abs(uv.y);
        float m = smoothstep(1.0, 0.9, d);
        float edge = exp(-pow((1.0 - d) * 9.0, 2.0));
        o = emit(hot(c, 0.3 + 0.6 * edge), m * (0.6 + 1.1 * edge), 0.6);
    } else {                                // ray: tapered streak, uv.x along, uv.y across
        float y = uv.y;
        float core = exp(-y * y * 5.0);
        float along = 1.0 - smoothstep(0.55, 1.0, uv.x);
        o = emit(hot(c, 0.5 * core), core * along * 1.4, 0.35);
    }
    fragColor = o * A;
}
