package hook.sky;

/** The program that paints a sky. Two steps: soft things at a third of the size, then everything sharp at full size. */
final class SkyShader {
    static final String VSH = """
        #version 330
        layout(std140) uniform SkyData {
            mat4 Inv;
            vec4 Top;
            vec4 Mid;
            vec4 Low;
            vec4 Glow;
            vec4 Sun;
            vec4 Body;
            vec4 Cloud;
            vec4 GalA;
            vec4 GalB;
            vec4 AurA;
            vec4 AurB;
            vec4 Misc;
        };
        out vec2 ndc;
        out vec2 uv;
        void main() {
            vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
            uv = p;
            ndc = p * 2.0 - 1.0;
            gl_Position = vec4(ndc, 1.0, 1.0);
            if (Misc.x > 0.5) ndc.y = -ndc.y;
        }
        """;

    private static final String HEAD = """
        #version 330
        layout(std140) uniform SkyData {
            mat4 Inv;
            vec4 Top;
            vec4 Mid;
            vec4 Low;
            vec4 Glow;
            vec4 Sun;
            vec4 Body;
            vec4 Cloud;
            vec4 GalA;
            vec4 GalB;
            vec4 AurA;
            vec4 AurB;
            vec4 Misc;   // upside down, seconds, size of a pixel, turn angle
        };
        in vec2 ndc;
        in vec2 uv;
        out vec4 fragColor;

        float hash(vec3 p) {
            p = fract(p * 0.1031);
            p += dot(p, p.zyx + 31.32);
            return fract((p.x + p.y) * p.z);
        }
        float hash2(vec2 p) {
            vec3 q = fract(vec3(p.xyx) * 0.1031);
            q += dot(q, q.yzx + 33.33);
            return fract((q.x + q.y) * q.z);
        }
        vec3 hash3(vec3 p) {
            p = fract(p * vec3(0.1031, 0.1030, 0.0973));
            p += dot(p, p.yxz + 33.33);
            return fract((p.xxy + p.yxx) * p.zyx);
        }
        float noise(vec3 p) {
            vec3 i = floor(p), f = fract(p);
            f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
            return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
                mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
        }
        float noise(vec2 p) {
            vec2 i = floor(p), f = fract(p);
            f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
            return mix(mix(hash2(i), hash2(i + vec2(1, 0)), f.x), mix(hash2(i + vec2(0, 1)), hash2(i + vec2(1, 1)), f.x), f.y);
        }
        float fbm(vec3 p) {
            float s = 0.0, a = 0.5;
            for (int i = 0; i < 5; i++) {
                s += a * noise(p);
                p = p.yzx * 2.03 + 17.3;
                a *= 0.5;
            }
            return s;
        }
        float fbm(vec2 p) {
            float s = 0.0, a = 0.5;
            for (int i = 0; i < 5; i++) {
                s += a * noise(p);
                p = mat2(1.6, 1.2, -1.2, 1.6) * p + 9.7;
                a *= 0.5;
            }
            return s;
        }
        vec3 ray() {
            vec4 a = Inv * vec4(ndc, -0.9, 1.0), b = Inv * vec4(ndc, 0.9, 1.0);
            return normalize(b.xyz / b.w - a.xyz / a.w);
        }
        // the stars and the galaxy turn slowly around a leaning axis
        vec3 turned(vec3 d) {
            vec3 k = normalize(vec3(0.35, 0.86, 0.36));
            float c = cos(Misc.w), s = sin(Misc.w);
            return d * c + cross(k, d) * s + k * dot(k, d) * (1.0 - c);
        }
        const vec3 BAND = vec3(0.62, 0.42, -0.66);
        """;

    /** Galaxy, northern lights and clouds: light as square root, alpha = how much of the sky behind is covered. */
    static final String SOFT = HEAD + """
        vec3 galaxy(vec3 dir) {
            vec3 s = turned(dir);
            float d = dot(s, normalize(BAND));
            float w = fbm(s * 2.1 + 3.1);
            float wide = exp(-d * d * 2.2), band = exp(-d * d * (9.0 + 8.0 * w));
            float a = fbm(s * 3.1 + w * 1.7), b = fbm(s * 4.3 - w * 1.4 + 11.0), dust = fbm(s * 7.5 + w * 2.2 + 5.0);
            float lane = smoothstep(0.42, 0.66, dust) * exp(-d * d * 60.0);
            vec3 c = GalA.rgb * (band * smoothstep(0.22, 0.8, a) * 1.05 + wide * smoothstep(0.42, 0.8, a) * 0.3);
            c += GalB.rgb * (band * smoothstep(0.35, 0.78, b) * 0.95 + wide * smoothstep(0.52, 0.85, b) * 0.28);
            c += mix(GalA.rgb, vec3(1.0), 0.65) * pow(band, 3.0) * smoothstep(0.2, 0.75, a) * 0.42;
            return c * (1.0 - 0.78 * lane) * GalA.a;
        }
        vec3 aurora(vec3 dir) {
            if (dir.y < 0.015) return vec3(0.0);
            vec3 sum = vec3(0.0);
            float t = Misc.y * 0.045, flat_ = 1.0 / (dir.y + 0.07);
            vec2 to = dir.xz * flat_;
            float jitter = hash2(gl_FragCoord.xy) - 0.5;
            for (int i = 0; i < 26; i++) {
                float k = (float(i) + jitter * 0.8) / 26.0, high = 1.0 + k * 0.85;
                vec2 p = to * high * 0.5;
                float bend = noise(p * 0.55 + vec2(t, -t * 0.6)) * 2.6;
                float q = p.x * 0.35 + p.y * 0.9 + bend;
                float line = abs(fract(q * 0.42 + 0.17 * noise(p * 1.5 - t)) - 0.5) * 2.0;
                float sheet = pow(1.0 - line, 9.0);
                float fringe = 0.45 + 0.55 * noise(vec2(p.x * 7.0 - p.y * 2.6 + bend * 3.0, t * 9.0));
                float patch_ = smoothstep(0.3, 0.72, noise(p * 0.42 + vec2(-t * 0.7, t * 0.4) + 5.0));
                float height = (1.0 - exp(-k * 18.0)) * exp(-k * 3.1);
                sum += mix(AurA.rgb, AurB.rgb, smoothstep(0.1, 0.75, k)) * sheet * fringe * patch_ * height;
            }
            return sum * 0.30 * AurA.a * smoothstep(0.015, 0.2, dir.y) * exp(-length(to) * 0.06);
        }
        void main() {
            vec3 dir = ray(), light = vec3(0.0);
            if (GalA.a > 0.001) light += galaxy(dir) * smoothstep(-0.12, 0.2, dir.y);
            if (AurA.a > 0.001) light += aurora(dir);
            float cover = 0.0;
            vec3 tint = vec3(0.0);
            if (Cloud.a > 0.001 && dir.y > 0.004) {
                vec2 p = dir.xz / (dir.y + 0.13) * 0.85 + Misc.y * vec2(0.0055, 0.0028);
                vec2 w = vec2(fbm(p * 0.7 + 4.0), fbm(p * 0.7 + 21.0)) - 0.5;
                float big = fbm(p * 0.62 + w * 0.9), fine = fbm(p * 2.3 + w * 1.6 + 3.0);
                float den = big * 0.8 + fine * 0.2, edge = 0.70 - 0.42 * Cloud.a;
                cover = smoothstep(edge, edge + 0.17, den);
                // what the sun reaches
                vec2 toSun = normalize(Sun.xz + 1e-4) * 0.16;
                float there = fbm((p + toSun) * 0.62 + w * 0.9) * 0.8 + fbm((p + toSun) * 2.3 + w * 1.6 + 3.0) * 0.2;
                float lit = clamp(0.62 + (den - there) * 4.2 - (den - edge) * 0.75, 0.0, 1.0);
                float near = pow(max(dot(dir, Sun.xyz), 0.0), 6.0);
                vec3 bright = mix(Cloud.rgb, min(Glow.rgb * 1.08 + 0.06, 1.0), near * 0.55 * min(Glow.a, 1.0)), dark = mix(Cloud.rgb * 0.74, mix(Mid.rgb, Low.rgb, 0.35), 0.58);
                tint = mix(dark, bright, smoothstep(0.1, 0.95, lit));
                // thin edges in front of the sun shine
                tint += Glow.rgb * near * near * (1.0 - cover) * 0.5 * min(Glow.a, 1.0);
                float far = smoothstep(0.004, 0.2, dir.y);
                tint = mix(Low.rgb, tint, 0.35 + 0.65 * far);
                cover *= far * 0.94;
            }
            vec3 c = light * (1.0 - cover) + tint * cover;
            fragColor = vec4(sqrt(clamp(c, 0.0, 1.0)) + (hash2(gl_FragCoord.xy + 7.0) - 0.5) / 255.0, cover);
        }
        """;

    static final String SHARP = HEAD + """
        uniform sampler2D SoftSampler;

        vec3 starLayer(vec3 s, float cells, float share, float px, float power) {
            vec3 p = s * cells, cell = floor(p), h = hash3(cell + cells), at = cell + 0.2 + 0.6 * h;
            float away = abs(length(at) - cells);
            if (away > 0.36 || hash(cell + 5.7) > share) return vec3(0.0);
            float big = hash(cell + 91.0);
            big = big * big * big * big;
            // room to the edge of the cell, so no star gets cut off
            vec3 on = normalize(at) * cells - cell, edge = min(on, 1.0 - on);
            float room = min(edge.x, min(edge.y, edge.z));
            if (room < 0.03) return vec3(0.0);
            float d = distance(normalize(at), s), r = px * (0.58 + 1.1 * big) * Mid.a;
            float k = (exp(-d * d / (r * r)) + 0.2 * big * exp(-d / (r * 2.2))) * (1.0 - smoothstep(0.45 * room, room, d * cells));
            float blink = 0.78 + 0.22 * sin(Misc.y * (0.8 + 2.6 * h.x) + h.y * 40.0);
            vec3 tone = mix(vec3(0.72, 0.83, 1.0), vec3(1.0, 0.86, 0.7), smoothstep(0.35, 0.95, h.z));
            return mix(vec3(1.0), tone, 0.75) * k * blink * (0.28 + 0.95 * big + 0.25 * power);
        }
        float crater(vec3 n, float cells) {
            vec3 p = n * cells, c = floor(p);
            float out_ = 0.0;
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                vec3 g = c + vec3(x, y, z), h = hash3(g + 13.0);
                float r = 0.16 + 0.34 * h.x * h.y, d = distance(p, g + h) / r;
                out_ += (smoothstep(1.25, 1.0, d) * smoothstep(0.72, 1.0, d) * 0.55 - smoothstep(1.0, 0.55, d) * 0.5) * step(h.z, 0.75);
            }
            return out_;
        }
        void main() {
            vec3 dir = ray();
            float h = dir.y, px = Misc.z;
            vec3 col = mix(mix(Low.rgb, Mid.rgb, smoothstep(0.0, Low.a, h)), Top.rgb, smoothstep(Low.a * 0.45, min(1.0, Low.a * 1.9 + 0.12), h));
            if (h < 0.0) col = mix(Low.rgb, mix(Low.rgb, Top.rgb, 0.65) * 0.62, smoothstep(0.0, 0.55, -h));
            float dark = 1.0 - smoothstep(0.25, 0.75, dot(col, vec3(0.3, 0.5, 0.2)));

            float sd = dot(dir, Sun.xyz), open = acos(clamp(sd, -1.0, 1.0)), R = Sun.w;
            // light around the sun: a wide one along the horizon, a middle one and a tight one
            float low = exp(-abs(h) * 3.4), away = max(open - R, 0.0);
            float g = 0.52 * exp(-open * open * 1.5) * low + 0.34 * exp(-away * 3.6) + 0.30 * exp(-away * 13.0);
            if (Body.a < 0.5) g *= 0.55;
            vec3 shine = min(Glow.rgb * g * Glow.a, vec3(0.96));

            vec4 soft = texture(SoftSampler, uv);
            float clear = 1.0 - soft.a;

            vec3 stars = vec3(0.0);
            if (Top.a > 0.001 && h > -0.12) {
                vec3 s = turned(dir);
                float band = exp(-pow(dot(s, normalize(BAND)), 2.0) * 9.0) * min(GalA.a, 1.0);
                stars = starLayer(s, 24.0, 0.34, px * 1.35, 1.0) + starLayer(s, 47.0, 0.4 + 0.3 * band, px * 1.05, 0.4) + starLayer(s, 83.0, 0.34 + 0.5 * band, px * 0.85, 0.1) * 0.8;
                stars *= min(Top.a, 2.0) * (0.35 + 0.65 * dark) * smoothstep(-0.12, 0.16, h);
                if (AurB.a > 0.001) for (int i = 0; i < 2; i++) {
                    // shooting stars
                    float T = Misc.y / (9.0 - 4.5 * min(AurB.a, 1.0)) + float(i) * 0.47, id = floor(T), f = fract(T) * 7.0;
                    if (f > 1.0) continue;
                    vec3 r = hash3(vec3(id, float(i) * 7.0 + 3.0, 1.7)) * 2.0 - 1.0;
                    vec3 from = normalize(vec3(r.x, 0.55 + 0.35 * abs(r.y), r.z)), way = normalize(cross(from, normalize(vec3(r.z, 0.4, -r.x))));
                    if (way.y > 0.0) way = -way;
                    float run = f * 0.62, len = 0.2 * sin(f * 3.14159);
                    vec3 head = from + way * run;
                    float along = clamp(dot(dir - head, -way), 0.0, len + 1e-4), dist = length(dir - head + way * along);
                    float fade = (1.0 - along / (len + 1e-4)) * sin(f * 3.14159);
                    stars += vec3(0.86, 0.93, 1.0) * (exp(-dist * dist / (px * px * 2.2)) * 1.3 + exp(-dist / (px * 5.0)) * 0.25) * fade * min(AurB.a, 1.0);
                }
            }
            col = 1.0 - (1.0 - col) * (1.0 - shine);

            // sun, moon or planet
            float solid = 0.0;
            vec3 skin = vec3(0.0);
            if (Body.a > 0.5 && open < R * 2.8) {
                vec3 u = normalize(cross(abs(Sun.y) > 0.99 ? vec3(0, 0, 1) : vec3(0, 1, 0), Sun.xyz)), v = cross(Sun.xyz, u);
                vec2 q = vec2(dot(dir, u), dot(dir, v)) / sin(R);
                float r = length(q), aa = px / R * 0.9;
                if (Body.a < 1.5) {
                    solid = 1.0 - smoothstep(0.93 - aa, 1.02 + aa, r);
                    skin = mix(Body.rgb, vec3(1.0), 0.45 + 0.55 * sqrt(max(1.0 - r * r, 0.0)));
                } else if (Body.a < 2.5) {
                    solid = 1.0 - smoothstep(1.0 - aa, 1.0 + aa, r);
                    if (r < 1.02) {
                        vec3 n = vec3(q, sqrt(max(1.0 - r * r, 0.0)));
                        float sea = smoothstep(0.42, 0.62, fbm(n * 1.7 + 2.3)), dust = fbm(n * 7.0);
                        float rim = crater(n, 3.0) * 0.8 + crater(n + 4.0, 6.5) * 0.5;
                        float shade = clamp(0.34 + 0.8 * dot(normalize(n + 0.25 * vec3(rim, -rim, 0.0)), normalize(vec3(0.42, 0.42, 0.8))), 0.0, 1.0);
                        skin = Body.rgb * (0.84 + 0.3 * dust - 0.27 * sea + 0.16 * rim) * (0.3 + 0.78 * shade);
                    }
                } else {
                    float c = cos(0.42), s = sin(0.42);
                    q = mat2(c, s, -s, c) * q;
                    float ball = 1.0 - smoothstep(1.0 - aa, 1.0 + aa, r);
                    vec3 l = normalize(vec3(-0.55, 0.45, 0.7));
                    if (ball > 0.0) {
                        vec3 n = vec3(q, sqrt(max(1.0 - r * r, 0.0)));
                        // the ring leans towards you, so the bands are seen a little from above
                        float lat = n.y * 0.95 + n.z * 0.3, wave = fbm(vec3(n.x * 1.6 + n.z, lat * 7.0, 3.0));
                        float bands = 0.5 + 0.5 * sin(lat * 13.0 + wave * 3.2);
                        skin = mix(Body.rgb * vec3(0.62, 0.55, 0.6), min(Body.rgb * 1.16 + 0.05, 1.0), bands * 0.75 + wave * 0.3);
                        float ringShade = length(vec2(n.x, (n.y + 0.26) / 0.3));
                        skin *= 0.10 + 1.0 * smoothstep(-0.12, 0.85, dot(n, l));
                        skin *= 1.0 - 0.4 * smoothstep(1.3, 1.45, ringShade) * smoothstep(2.2, 2.0, ringShade) * step(n.y, 0.0);
                        solid = ball;
                    }
                    float e = length(vec2(q.x, q.y / 0.3));
                    float ring = smoothstep(1.36, 1.4, e) * smoothstep(2.32, 2.26, e);
                    if (ring > 0.0 && (q.y < 0.0 || ball < 0.999)) {
                        float grain = 0.55 + 0.45 * noise(vec2(e * 21.0, 1.0)), gap = smoothstep(0.02, 0.05, abs(e - 1.92));
                        float alpha = ring * (0.35 + 0.6 * grain) * gap * 0.92;
                        if (q.y >= 0.0) alpha *= 1.0 - ball;
                        // the planet throws its shadow on the ring behind it
                        float shade = q.y > 0.0 && q.x > 0.0 ? 1.0 - 0.75 * smoothstep(1.25, 0.9, length(q - vec2(0.75, 0.15))) : 1.0;
                        vec3 dustc = mix(Body.rgb, vec3(1.0), 0.28) * (0.62 + 0.4 * grain) * shade;
                        skin = mix(skin, dustc, alpha / max(alpha + solid * (1.0 - alpha), 1e-4));
                        solid = alpha + solid * (1.0 - alpha);
                    }
                }
            }
            col += stars * (1.0 - solid);
            if (solid > 0.0) {
                // the sun and the moon set behind the horizon
                solid *= smoothstep(-0.012, 0.004, h);
                col = mix(col, skin, solid);
            }
            // clouds go over the moon, the galaxy does not; a sun still shines through thin clouds
            bool day = Body.a > 0.5 && Body.a < 1.5;
            if (day) clear = mix(clear, 1.0, solid * 0.55);
            col = col * clear + soft.rgb * soft.rgb * mix(1.0 - solid, 1.0, smoothstep(0.0, 0.3, soft.a));
            if (day) {
                vec3 bloom = mix(Glow.rgb, vec3(1.0), 0.45) * (0.5 * exp(-away * 22.0) + 0.16 * exp(-away * 6.0)) * (0.35 + 0.65 * clear) * min(Glow.a, 1.2) * smoothstep(-0.02, 0.03, h);
                col = 1.0 - (1.0 - min(col, 1.0)) * (1.0 - min(bloom, 0.95));
            }
            fragColor = vec4(col + (hash2(gl_FragCoord.xy + fract(Misc.y) * 61.0) - 0.5) / 255.0, 1.0);
        }
        """;

    private SkyShader() {
    }
}
