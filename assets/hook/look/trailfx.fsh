// World trails (Player Trails): smoke, wind, fire, frost, stardust, wisps, footprints.
// Aux.x = kind + seed * 0.999, Aux.y = age 0..1. Output is premultiplied (glows have alpha 0 = additive).
in vec2 vUV;
in vec4 vColor;
in vec2 vAux;
out vec4 fragColor;


float hash12(vec2 p) { vec3 p3 = fract(vec3(p.xyx) * 0.1031); p3 += dot(p3, p3.yzx + 33.33); return fract((p3.x + p3.y) * p3.z); }
float vnoise(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i), hash12(i + vec2(1, 0)), f.x), mix(hash12(i + vec2(0, 1)), hash12(i + vec2(1, 1)), f.x), f.y); }
float fbm(vec2 p) { float s = 0.0, a = 0.5; for (int i = 0; i < 4; i++) { s += a * vnoise(p); p = p * 2.03 + 7.1; a *= 0.5; } return s / 0.9375; }
float voronoiEdge(vec2 p) {
    vec2 g = floor(p), f = fract(p);
    float d1 = 8.0, d2 = 8.0;
    for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
        vec2 b = vec2(float(i), float(j));
        vec2 o = vec2(hash12(g + b), hash12(g + b + 17.3));
        float d = length(b + o - f);
        if (d < d1) { d2 = d1; d1 = d; } else if (d < d2) d2 = d;
    }
    return d2 - d1;
}

void main() {
    float kind = floor(vAux.x + 0.0005);
    float seed = fract(vAux.x) / 0.999;
    float age = vAux.y;
    vec2 p = vUV;
    vec3 c = vColor.rgb;
    float op = vColor.a;
    int k = int(kind + 0.5);

    if (k == 0) {                               // smoke puff: billowy, lit from above
        float d = length(p);
        if (d > 1.0) discard;
        vec2 q = p * 1.6 + seed * 13.0;
        float n = fbm(q + vec2(uTime * 0.08, -uTime * 0.05)) * 0.65 + fbm(q * 2.3 - uTime * 0.1) * 0.35;
        float m = smoothstep(1.0, 0.25, d + (0.5 - n) * 0.7);
        float light = 0.62 + 0.38 * clamp(dot(normalize(vec3(p, sqrt(max(0.0, 1.0 - d * d)))), normalize(vec3(-0.4, 0.8, 0.45))), 0.0, 1.0);
        vec3 smoke = mix(vec3(0.52, 0.53, 0.56), c, 0.45) * light * (0.85 + 0.3 * n);
        float a = m * op;
        fragColor = vec4(smoke * a, a);
        return;
    }
    if (k == 1) {                               // wind streak
        float y = p.y;
        float core = exp(-y * y * 9.0);
        float glow = exp(-y * y * 2.0) * 0.35;
        vec3 col = mix(c, vec3(1.0), 0.6) * core + c * glow;
        fragColor = vec4(col * op * 0.9, core * op * 0.25);
        return;
    }
    if (k == 2) {                               // flame tongue, uv.x -1..1 across, uv.y 0..1 up
        float x = p.x, y = p.y;
        float n = fbm(vec2(x * 2.5 + seed * 7.0, y * 3.0 - uTime * 4.5));
        float w = (1.0 - y) * (0.75 + 0.35 * n);
        float m = smoothstep(w, w - 0.35, abs(x) + (n - 0.5) * 0.35 * y) * smoothstep(1.0, 0.55, y + (n - 0.5) * 0.3);
        float core = smoothstep(0.55, 0.0, abs(x) + y * 0.8 - n * 0.2);
        vec3 col = mix(c, vec3(1.0, 0.85, 0.45), core) * (1.0 + core);
        fragColor = vec4(col * m * op * 1.4, m * op * 0.35);
        return;
    }
    if (k == 3) {                               // ember
        float d = dot(p, p);
        float m = exp(-d * 5.0);
        fragColor = vec4(mix(c, vec3(1.0, 0.9, 0.6), exp(-d * 18.0)) * m * op * 1.6, 0.0);
        return;
    }
    if (k == 4) {                               // frost decal
        float d = length(p);
        float ang = atan(p.y, p.x);
        float spikes = 0.62 + 0.3 * vnoise(vec2(ang * 3.0, seed * 9.0)) + 0.18 * pow(abs(cos(ang * 3.0 + seed * 6.0)), 10.0);
        float m = smoothstep(spikes, spikes - 0.18, d);
        float crystal = 1.0 - smoothstep(0.0, 0.06, voronoiEdge(p * 4.0 + seed * 11.0));
        float fern = pow(abs(cos(ang * 6.0)), 30.0) * smoothstep(spikes, 0.1, d);
        vec3 col = mix(c * 0.6, vec3(0.9, 0.97, 1.0), crystal * 0.6 + fern * 0.5);
        float a = m * (0.35 + crystal * 0.35 + fern * 0.3) * op;
        fragColor = vec4(col * a + c * (crystal + fern) * m * op * 0.35, a);
        return;
    }
    if (k == 5) {                               // star sparkle
        float d = length(p);
        float cross = exp(-abs(p.x) * 14.0) * exp(-abs(p.y) * 2.2) + exp(-abs(p.y) * 14.0) * exp(-abs(p.x) * 2.2);
        float m = exp(-d * d * 10.0) + cross * 0.8;
        fragColor = vec4(mix(c, vec3(1.0), 0.55) * m * op * 1.3, 0.0);
        return;
    }
    if (k == 6) {                               // wisp
        float d = dot(p, p);
        float m = exp(-d * 3.2);
        fragColor = vec4((c * m + vec3(1.0) * exp(-d * 16.0) * 0.6) * op, 0.0);
        return;
    }
    if (k == 7) {                               // glowing footprint (uv.x across, uv.y along the step)
        vec2 q = vec2(p.y, -p.x);                 // toes point along the step
        float sole = length((q - vec2(0.0, -0.15)) * vec2(2.6, 1.25)) - 0.55;
        float heel = length((q - vec2(0.0, 0.55)) * vec2(2.4, 2.6)) - 0.42;
        float toes = 1e3;
        for (int i = 0; i < 4; i++) {
            float fi = float(i);
            vec2 tc = vec2((fi - 1.5) * 0.17 * (seed < 0.5 ? 1.0 : -1.0), -0.82 + abs(fi - 1.5) * 0.06);
            toes = min(toes, length(q - tc) - (0.085 - fi * 0.008));
        }
        float sd = min(min(sole, heel), toes);
        float m = smoothstep(0.02, -0.02, sd);
        float rim = exp(-abs(sd) * 40.0);
        float pulse = 0.75 + 0.25 * sin(uTime * 3.0 + seed * 6.0);
        float a = (m * 0.55 + rim * 0.5) * op;
        fragColor = vec4(c * (m * 0.8 + rim * 1.4) * pulse * op, a * 0.4);
        return;
    }
    // k == 8: scorch under a flame
    float d = length(p);
    float n = vnoise(p * 4.0 + seed * 9.0);
    float m = smoothstep(0.9, 0.2, d + (n - 0.5) * 0.4);
    float ring = exp(-abs(d - 0.35 - n * 0.2) * 14.0);
    fragColor = vec4(vec3(0.02) * m * op + c * ring * op * 0.5 * (1.0 - age), m * op * 0.5);
}
