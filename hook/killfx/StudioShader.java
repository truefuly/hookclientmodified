package hook.killfx;

import com.mojang.blaze3d.shaders.ShaderType;
import net.minecraft.class_12289;
import net.minecraft.class_2960;

/** The shader programs behind {@link Studio}: paint with clear coat, metal, rubber, paper, glass and glowing spirits. */
final class StudioShader {
    /** Ways a model can be drawn: still, many copies at once, with bones. */
    static final int STILL = 0, MANY = 1, BONES = 2;
    static final class_2960[] LOOK = {id("studio"), id("studio_many"), id("studio_bones")}, CAST = {id("studio_cast"), id("studio_cast_many"), id("studio_cast_bones")};

    private StudioShader() {
    }

    private static class_2960 id(String s) {
        return class_2960.method_60655("hook", "core/killfx_" + s);
    }

    private static final String HEAD = """
        layout(std140) uniform Projection {
            mat4 ProjMat;
        };
        layout(std140) uniform KillFx {
            mat4 ViewMat;
            vec4 Depth;
            vec4 Screen;
        };
        layout(std140) uniform KillModel {
            mat4 Model;
            mat4 Nrm;
            vec4 Tint;
            vec4 Env;
            vec4 Ground;
            vec4 Dent;
            vec4 Push;
            vec4 Look;
            vec4 Bulb[16];
        };
        """;

    private static final String CORNER = """
        in vec3 Position;
        in vec4 Color;
        in vec2 UV0;
        in ivec2 UV1;
        in ivec2 UV2;
        vec3 oct(vec2 e) {
            vec3 n = vec3(e, 1.0 - abs(e.x) - abs(e.y));
            if (n.z < 0.0) n.xy = (1.0 - abs(n.yx)) * vec2(n.x >= 0.0 ? 1.0 : -1.0, n.y >= 0.0 ? 1.0 : -1.0);
            return normalize(n);
        }
        float bumps(vec3 p) {
            return sin(p.x * 9.0 + sin(p.y * 13.0) * 1.7) * sin(p.y * 11.0 + sin(p.z * 8.0) * 1.3) * 0.6 + sin(p.x * 23.0 + p.y * 17.0 + p.z * 19.0) * 0.25;
        }
        vec3 push(vec3 p) {
            // sheet metal gives way around the point that got hit
            float k = clamp(1.0 - distance(p, Dent.xyz) / max(0.001, Dent.w), 0.0, 1.0);
            return Push.xyz * (k * k * (3.0 - 2.0 * k)) * (1.0 + 0.32 * bumps(p));
        }
        void main() {
            vec3 p = Position, n = oct(vec2(UV1) / 32767.0);
            ivec2 s = UV2 & 65535;
            mat = vec4(float(s.x & 255), float(s.x >> 8), float(s.y & 255), float(s.y >> 8)) / 255.0;
            uv = UV0;
            tint = Color;
            if (Dent.w > 0.0) {
                vec3 o = push(p), t = normalize(cross(n, abs(n.y) < 0.9 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0))), b = cross(n, t);
                vec3 q = p + o, a = p + t * 0.012, c = p + b * 0.012;
                if (dot(o, o) > 1e-8) n = normalize(cross(a + push(a) - q, c + push(c) - q));
                p = q;
            }
        """;

    private static final String[] PLACE = {"""
            pos = (Model * vec4(p, 1.0)).xyz;
            nor = mat3(Nrm) * n;
        """, """
            int i = gl_InstanceID * 4;
            vec4 q = vec4(p, 1.0);
            pos = vec3(dot(Row[i], q), dot(Row[i + 1], q), dot(Row[i + 2], q));
            nor = vec3(dot(Row[i].xyz, n), dot(Row[i + 1].xyz, n), dot(Row[i + 2].xyz, n));
            if (Look.y < 1.5 || UV0.x > 0.5) tint.rgb *= Row[i + 3].rgb;
        """, """
            int a = int(Color.r * 255.0 + 0.5) * 3, b = int(Color.g * 255.0 + 0.5) * 3;
            vec4 q = vec4(p, 1.0), x = mix(Row[a], Row[b], Color.b), y = mix(Row[a + 1], Row[b + 1], Color.b), z = mix(Row[a + 2], Row[b + 2], Color.b);
            pos = (Model * vec4(dot(x, q), dot(y, q), dot(z, q), 1.0)).xyz;
            nor = mat3(Nrm) * vec3(dot(x.xyz, n), dot(y.xyz, n), dot(z.xyz, n));
            tint = vec4(1.0, 1.0, 1.0, Color.a);
        """};

    private static String vary(String way) {
        return way + " vec3 pos;\n" + way + " vec3 nor;\n" + way + " vec4 tint;\n" + way + " vec2 uv;\n" + way + " vec4 mat;\n";
    }

    private static String vertex(int way, boolean cast) {
        return (cast ? World.BLOCK : "#version 330\n") + HEAD + (way == STILL ? "" : "layout(std140) uniform KillRows {\n    vec4 Row[512];\n};\n") + vary("out") + (cast ? "out float high;\n" : "") + CORNER + PLACE[way]
            + (cast ? "    vec4 w = ShadowMat * vec4(pos, 1.0);\n    gl_Position = vec4(w.xy, 0.0, 1.0);\n    high = w.z;\n}\n" : "    gl_Position = ProjMat * ViewMat * vec4(pos, 1.0);\n}\n");
    }

    private static final String LIGHT = """
        uniform sampler2D SkySampler;
        uniform sampler2D ColorMap;
        uniform sampler2D BumpMap;
        uniform sampler2D SurfaceMap;
        out vec4 fragColor;
        const vec3 SUN = vec3(0.3594, 0.8386, -0.4093);

        vec3 tile(vec2 from, vec2 size, vec2 at) {
            vec4 c = textureLod(SkySampler, (from + 0.5 + at * (size - 1.0)) / vec2(512.0, 352.0), 0.0);
            c.rgb *= c.a;
            return c.rgb * c.rgb * 8.0;
        }
        vec3 sky(vec3 d, float rough) {
            vec2 a = vec2(atan(d.z, d.x) / 6.2831853 + 0.5, acos(clamp(d.y, -1.0, 1.0)) / 3.14159265);
            float l = rough < 0.3 ? rough / 0.3 : rough < 0.7 ? 1.0 + (rough - 0.3) / 0.2 : 3.0 + min(1.0, (rough - 0.7) / 0.25);
            int i = int(min(l, 3.0));
            vec3 x = i == 0 ? tile(vec2(0.0), vec2(512.0, 256.0), a) : tile(vec2(float(i - 1) * 128.0, 256.0), vec2(128.0, 64.0), a);
            return mix(x, tile(vec2(float(i) * 128.0, 256.0), vec2(128.0, 64.0), a), l - float(i));
        }
        vec3 around(vec3 d, float rough) {
            float w = 0.03 + rough * 0.9;
            vec3 land = Ground.rgb * mix(0.62, 1.05, rough) * (0.75 + 0.25 * d.y);
            return mix(land, sky(d, rough) * Ground.w, smoothstep(-w, w, d.y)) * Env.x;
        }
        float spot(float nh, float rough) {
            float a = max(0.0016, rough * rough * rough * rough), d = nh * nh * (a - 1.0) + 1.0;
            return a / (3.14159265 * d * d) * 0.25 / max(0.08, rough * rough * 0.5 + 0.1);
        }
        vec3 film(vec3 x) {
            x *= 0.82;
            return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
        }
        """;
    private static final String SURFACE = """
        void main() {
            vec3 v = -normalize(pos), n = normalize(nor), flatN = normalize(cross(dFdx(pos), dFdy(pos)));
            if (dot(flatN, v) < 0.0) flatN = -flatN;
            if (dot(n, flatN) < -0.25) n = -n;
            vec3 base = tint.rgb;
            float shade = tint.a, rough = mat.x, metal = mat.y, coat = mat.z;
            if (Look.y > 0.5 && Look.y < 1.5) {
                vec4 s = texture(SurfaceMap, uv);
                base *= texture(ColorMap, uv).rgb;
                shade *= s.r;
                rough = s.g;
                metal = s.b;
                vec3 b = texture(BumpMap, uv).rgb * 2.0 - 1.0, px = dFdx(pos), py = dFdy(pos);
                vec2 ux = dFdx(uv), uy = dFdy(uv);
                float d = ux.x * uy.y - uy.x * ux.y;
                if (abs(d) > 1e-14) {
                    vec3 t = (px * uy.y - py * ux.y) * sign(d), o = (py * ux.x - px * uy.x) * sign(d);
                    t = normalize(t - n * dot(n, t));
                    o = normalize(o - n * dot(n, o));
                    n = normalize(t * b.x - o * b.y + n * max(0.15, b.z));
                }
            }
            base = pow(base, vec3(2.2)) * (Look.y > 1.5 && uv.x < 0.5 ? vec3(1.0) : Tint.rgb);
            // bumps too small for a pixel make it rougher instead of sparkling
            vec3 dn = fwidth(n);
            rough = clamp(sqrt(rough * rough + min(0.18, dot(dn, dn) * 0.35)), 0.03, 1.0);
            float nv = max(0.02, dot(n, v));
            vec3 r = reflect(-v, n);
            if (Look.x > 1.5) {
                // spirits: a body of light with a burning outline; cloth is darker, hair paler
                float rim = pow(1.0 - nv, 2.4), lit = 0.3 + 0.7 * max(0.0, dot(n, vec3(0.28, 0.8, -0.53))), back = 0.35 * max(0.0, dot(n, vec3(0.75, 0.1, 0.65)));
                float run = sin(pos.y * 5.0 - Look.w * 9.0 + sin(pos.x * 3.0 + Look.w * 2.0) * 1.6) * sin(pos.x * 4.0 + pos.z * 4.0 + sin(pos.y * 2.5 - Look.w * 4.0) * 2.0);
                vec3 hue = Tint.rgb;
                vec3 c = mat.z > 0.9 ? hue * hue * 0.75 : mat.z > 0.3 ? mix(hue, vec3(1.0), 0.6) : hue;
                c = c * (lit + back) * (0.25 + 0.75 * shade) * 0.85 + hue * 0.07;
                c += mix(hue, vec3(1.0), 0.35) * rim * 1.5 + hue * smoothstep(0.55, 1.0, run) * 0.35;
                c += mix(hue, vec3(1.0), 0.7) * mat.w * mat.w * 3.0;
                fragColor = vec4(pow(film(c * 1.35), vec3(1.0 / 2.2)), Env.z * clamp(0.84 + rim, 0.0, 1.0));
                return;
            }
            vec3 f0 = mix(vec3(0.04), base, metal), dif = base * (1.0 - metal);
            vec4 k = rough * vec4(-1.0, -0.0275, -0.572, 0.022) + vec4(1.0, 0.0425, 1.04, -0.04);
            float f = min(k.x * k.x, exp2(-9.28 * nv)) * k.x + k.y;
            vec2 ab = vec2(-1.04, 1.04) * f + k.zw;
            // what stands close hides the sky in the mirror too
            float hide = clamp(pow(nv + shade, exp2(-16.0 * rough - 1.0)) - 1.0 + shade, 0.0, 1.0);
            vec3 col = dif * around(n, 1.0) * shade + around(r, rough) * (f0 * ab.x + ab.y) * hide;
            float sunny = max(0.0, dot(n, SUN)) * smoothstep(0.12, 0.55, shade) * Env.x * Env.y;
            vec3 sun = vec3(1.5, 1.4, 1.24), h = normalize(SUN + v);
            col += sun * sunny * (dif + f0 * min(40.0, spot(max(0.0, dot(n, h)), rough)));
            float cf = 0.0;
            if (coat > 0.01) {
                cf = coat * (0.04 + 0.96 * pow(1.0 - nv, 5.0));
                col = col * (1.0 - cf) + around(r, 0.0) * cf * hide + sun * sunny * coat * 0.04 * min(60.0, spot(max(0.0, dot(n, h)), 0.09));
            }
            float gleam = 0.0;
            for (int i = 0; i < int(Look.z); i++) {
                vec3 d = Bulb[i * 2].xyz - pos;
                float l = length(d), a = 1.0 - l / Bulb[i * 2].w;
                if (a <= 0.0) continue;
                d /= l;
                vec3 c = Bulb[i * 2 + 1].rgb * a * a * 1.5, hh = normalize(d + v);
                float s = min(12.0, spot(max(0.0, dot(n, hh)), max(0.16, mix(rough, 0.16, coat)))) * 0.35;
                col += c * ((0.2 + 0.8 * max(0.0, dot(n, d))) * dif * (0.4 + 0.6 * shade) + f0 * s);
                gleam += s * a * a * 0.1;
            }
            col += base * mat.w * Env.w;
            float alpha = Env.z;
            if (Look.x > 0.5) alpha *= clamp(0.2 + 0.8 * pow(1.0 - nv, 3.0) + dot(around(r, 0.0) * cf, vec3(0.33)) + gleam, 0.0, 1.0);
            col = pow(film(col), vec3(1.0 / 2.2));
            fragColor = vec4(mix(col, vec3(1.0), Tint.w), alpha);
        }
        """;
    private static final String FRAGMENT = "#version 330\n" + HEAD + vary("in") + LIGHT + SURFACE;
    private static final String SHADOW = "#version 330\nin float high;\nout vec4 fragColor;\nvoid main() {\n    fragColor = vec4(1.0, clamp(high, 0.0, 1.0), 0.0, 1.0);\n}\n";

    static final class_12289 SOURCES = (id, type) -> {
        for (int i = 0; i < 3; i++) {
            if (LOOK[i].equals(id)) return type == ShaderType.VERTEX ? vertex(i, false) : FRAGMENT;
            if (CAST[i].equals(id)) return type == ShaderType.VERTEX ? vertex(i, true) : SHADOW;
        }
        return null;
    };
}
