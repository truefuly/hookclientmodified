// Hit effects (HitFx). vAux.x = part, vAux.y = per-part value. Output is premultiplied (ONE, ONE_MINUS_SRC_ALPHA).
in vec2 vUV;
in vec4 vColor;
in vec2 vAux;
out vec4 fragColor;


const float PI = 3.14159265, TAU = 6.2831853;
float hash11(float p) { p = fract(p * 0.1031); p *= p + 33.33; p *= p + p; return fract(p); }
float hash12(vec2 p) { vec3 p3 = fract(vec3(p.xyx) * 0.1031); p3 += dot(p3, p3.yzx + 33.33); return fract((p3.x + p3.y) * p3.z); }
float vnoise(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i), hash12(i + vec2(1, 0)), f.x), mix(hash12(i + vec2(0, 1)), hash12(i + vec2(1, 1)), f.x), f.y); }
float fbm(vec2 p) { return vnoise(p) * 0.5 + vnoise(p * 2.03 + 7.1) * 0.3 + vnoise(p * 4.1 + 3.3) * 0.2; }
float aa(float d) { float w = fwidth(d) * 0.8 + 1e-4; return smoothstep(w, -w, d); }
vec3 hot(vec3 c, float k) { return mix(c, vec3(1.0), clamp(k, 0.0, 1.0)); }
// emissive: rgb adds, alpha only slightly occludes
vec4 emit(vec3 c, float i, float occl) { i = max(i, 0.0); return vec4(c * i, clamp(i * occl, 0.0, 1.0)); }

void main() {
    int part = int(vAux.x + 0.5);
    float k = vAux.y;
    vec2 uv = vUV;
    vec3 c = vColor.rgb;
    float A = vColor.a;
    vec4 o = vec4(0.0);

    if (part == 0) {                        // flash: hot core + wide bloom + faint cross flare
        float r = length(uv);
        vec2 a = abs(uv);
        float flare = exp(-a.y * 26.0) * exp(-a.x * 2.4) + exp(-a.x * 26.0) * exp(-a.y * 2.4);
        float I = exp(-r * r * 22.0) * 1.8 + exp(-r * r * 4.0) * 0.6 + flare * 0.35;
        o = emit(hot(c, 0.55 + 0.45 * exp(-r * r * 30.0)), I, 0.3);
    } else if (part == 1) {                 // slash: uv.x along the arc 0..1, uv.y -1 inner .. 1 cutting edge; k = life 0..1
        float u = uv.x, v = uv.y;
        // the blade sweeps in from one end, then the tail eats it from behind
        float head = smoothstep(0.0, 0.22, k) * 1.25;
        float tail = smoothstep(0.18, 0.95, k) * 1.1 - 0.1;
        float vis = smoothstep(head, head - 0.12, u) * smoothstep(tail - 0.04, tail + 0.14, u);
        float edge = exp(-pow((1.0 - v) * 6.0, 2.0));              // razor-bright outer edge
        float body = smoothstep(-1.0, 0.9, v) * 0.85;              // soft fill fading inward
        float streaks = 0.7 + 0.3 * vnoise(vec2(u * 26.0 - k * 9.0, v * 3.0));
        float thin = 1.0 - smoothstep(0.35, 1.0, k) * smoothstep(0.2, -1.0, v);   // thins to the edge as it fades
        float I = (edge * 2.2 + body * streaks) * vis * thin;
        o = emit(hot(c, 0.25 + 0.7 * edge), I, 0.45);
    } else if (part == 2) {                 // spike: tapered towards uv.x = 1
        float w = mix(1.0, 0.05, pow(uv.x, 0.9));
        float d = abs(uv.y) - w;
        float m = aa(d);
        float core = exp(-pow(uv.y / max(w, 0.05), 2.0) * 3.0);
        o = emit(hot(c, 0.4 + 0.5 * core * (1.0 - uv.x)), m * (0.7 + 0.8 * core), 0.6);
    } else if (part == 3) {                 // ring: k = life, thickness thins as it grows
        float r = length(uv);
        float w = mix(0.13, 0.025, k);
        float x = (r - (1.0 - w * 1.5)) / w;
        float ringI = exp(-x * x);
        float inner = smoothstep(1.0, 0.0, r) * 0.12 * (1.0 - k);      // faint distortion-like fill
        o = emit(hot(c, 0.35 * ringI), ringI * 1.6 + inner, 0.4);
        if (r > 1.0) o = vec4(0.0);
    } else if (part == 4) {                 // streak: head at uv.x = 1; k = 1 for liquid (ink) droplets
        float y = uv.y;
        float along = smoothstep(0.0, 0.85, uv.x);
        if (k > 0.5) {                      // ink droplet: solid, round head, not emissive
            float d = length(vec2((uv.x - 0.85) * 3.0, y)) - 0.9;
            float tailM = smoothstep(1.0, 0.0, abs(y) / max(0.12, along)) * along;
            float m = max(aa(d), tailM);
            o = vec4(c * m, m);
        } else {
            float core = exp(-y * y * 9.0);
            o = emit(hot(c, 0.6 * core), core * along * 1.6, 0.4);
        }
    } else if (part == 5) {                 // crack / bolt line: k = hotness
        float y = uv.y;
        float core = exp(-y * y * 14.0), halo = exp(-y * y * 2.0) * 0.35 * k;
        o = emit(hot(c, 0.4 + 0.5 * k) * core + c * halo, core * 1.5 + halo, 0.5);
    } else if (part == 6) {                 // glass shard: bright rim, cool body, k = glint
        vec2 b = vec2(uv.x, uv.y);
        float e = min(min(b.x, b.y), 1.0 - b.x - b.y);
        float rim = exp(-e * 30.0);
        float I = 0.35 + rim * 0.9 + k * 1.6;
        o = vec4(hot(c, 0.3 + 0.6 * k) * I, clamp(0.45 + rim * 0.4 + k * 0.4, 0.0, 1.0));
    } else if (part == 7) {                 // ink blot: noisy-edged splat, darker rim, k = seed
        float r = length(uv);
        float ang = atan(uv.y, uv.x);
        float n = fbm(vec2(ang * 1.6 + k, k * 0.37) * 1.7) * 0.55 + fbm(uv * 3.5 + k) * 0.25;
        float d = r - (0.48 + n * 0.5);
        float m = aa(d);
        float rim = smoothstep(-0.18, 0.0, d);
        vec3 col = mix(c * 0.8, c * 1.15 + 0.05, rim * 0.6);
        float paper = 0.85 + 0.15 * vnoise(uv * 18.0 + k);
        o = vec4(col * paper * m, m);
    } else if (part == 8) {                 // comic burst: jagged star, thick dark outline, white inner, k = seed
        float r = length(uv);
        float ang = atan(uv.y, uv.x) + PI;
        float N = 12.0;
        float seg = ang / TAU * N;
        float id = floor(seg), f = fract(seg);
        float h0 = hash11(id + k), h1 = hash11(mod(id + 1.0, N) + k);
        float outer = mix(0.78, 0.98, mix(h0, h1, 0.0));
        float tip = abs(f - 0.5) * 2.0;                 // 0 at the tip, 1 at the notch
        float R = mix(mix(0.78, 0.97, h0), 0.52, tip);
        float d = r - R;
        float fillM = aa(d);
        float line = aa(abs(d + 0.035) - 0.035);
        float inner = aa(r - R * 0.55);
        vec3 col = mix(c, hot(c, 0.85), inner);
        col = mix(col, c * 0.15, line);
        float halftone = step(0.5, fract((uv.x + uv.y) * 14.0)) * 0.08 * (1.0 - inner);
        o = vec4((col - halftone) * fillM, fillM);
    }
    fragColor = o * A;
}
