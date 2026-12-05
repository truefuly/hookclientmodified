"""Builds tung.glb: a detailed, realistic, rigged 3D "Tung Tung Tung Sahur".

A hand-carved wooden log figure: irregular split-log body with bark remnants and a knot, a carved face
(recessed glossy eyes with lids, brows, nose with nostrils, an open mouth with lips and single teeth),
branch-like arms with knuckled four-finger hands, stick legs with knees and carved feet, and a turned
baseball bat with grip tape in the right hand. Textures are painted procedurally at high resolution with
baked cavity shading (the game has no normal maps).

Pure Python (no numpy). Run: python tools/tung_model.py out.glb
The game bakes the GLB into its own .anc format (put it in config/hook/characters).
"""
import json
import math
import random
import struct
import sys
import zlib

random.seed(7)

# ---------------------------------------------------------------- noise
def png(w, h, pixels):
    raw = b"".join(b"\x00" + bytes(pixels[y * w * 4:(y + 1) * w * 4]) for y in range(h))
    def chunk(t, d):
        c = struct.pack(">I", len(d)) + t + d
        return c + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))

def clamp8(v):
    return max(0, min(255, int(v)))

def _h(ix, iy, seed):
    n = (ix * 374761393 + iy * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0

def vnoise(x, y, seed, px=0, py=0):
    """Smooth value noise; px/py > 0 make it tile with that period."""
    ix, iy = math.floor(x), math.floor(y)
    fx, fy = x - ix, y - iy
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    def g(a, b):
        if px: a %= px
        if py: b %= py
        return _h(a, b, seed)
    a = g(ix, iy) + (g(ix + 1, iy) - g(ix, iy)) * fx
    b = g(ix, iy + 1) + (g(ix + 1, iy + 1) - g(ix, iy + 1)) * fx
    return a + (b - a) * fy

def fbm(x, y, seed, octaves=4, px=0, py=0):
    s, amp, tot = 0.0, 0.5, 0.0
    for o in range(octaves):
        f = 2 ** o
        s += amp * vnoise(x * f, y * f, seed + o * 31, px * f if px else 0, py * f if py else 0)
        tot += amp
        amp *= 0.5
    return s / tot

def lerp(a, b, t):
    return a + (b - a) * t

def mixc(c1, c2, t):
    return tuple(lerp(c1[i], c2[i], t) for i in range(3))

# ---------------------------------------------------------------- textures
def wood_texture(size=1024):
    """Sanded pale wood seen along the grain: flowing annual lines, pores, rays, two knots, fine checks."""
    knots = [(0.22, 0.30, 0.030), (0.64, 0.58, 0.022), (0.86, 0.18, 0.016)]
    px = bytearray()
    for y in range(size):
        v = y / size
        for x in range(size):
            u = x / size
            du = u
            k = 0.0
            for (kx, ky, kr) in knots:
                dx = (u - kx + 0.5) % 1.0 - 0.5
                dy = v - ky
                d = math.hypot(dx * 2.0, dy)
                if d < kr * 4:
                    du += (kr * 4 - d) * 0.45 * (1 if dx > 0 else -1)
                if d < kr:
                    k = max(k, 1 - d / kr)
            warp = fbm(du * 3, v * 2, 11, 3, 3, 0) * 0.08
            lines = math.sin((du * 46 + warp * 40 + fbm(du * 6, v * 0.8, 12, 2, 6, 0) * 2.5) * math.pi * 2)
            late = max(0.0, lines) ** 3            # dark latewood lines
            cloud = fbm(du * 8, v * 3, 13, 4, 8, 0)
            pore = 1.0 if _h(int(du * size * 1.3), int(v * size * 0.18), 14) > 0.985 else 0.0
            ray = 1.0 if (_h(int(du * 220), int(v * 40), 15) > 0.993) else 0.0
            check = 0.0
            cv = fbm(du * 2, v * 0.5, 16, 2, 2, 0)
            if abs(((du * 5 + cv * 0.6) % 1.0) - 0.5) < 0.0035 and fbm(du * 4, v * 6, 17, 2, 4, 0) > 0.58:
                check = 1.0
            base = (222, 182, 128)
            dark = (168, 118, 70)
            c = mixc(base, dark, 0.15 + 0.45 * late + 0.25 * (cloud - 0.5))
            c = mixc(c, (236, 204, 156), ray * 0.5)
            c = mixc(c, (120, 80, 46), pore * 0.6)
            if k > 0:
                ring = 0.5 + 0.5 * math.sin(k * 26)
                c = mixc(c, mixc((96, 58, 30), (64, 36, 18), ring), min(1.0, k * 1.3))
            c = mixc(c, (70, 44, 24), check * 0.85)
            # weathering: a touch greyer and darker towards the top and bottom of the log
            edge = max(0.0, abs(v - 0.5) * 2 - 0.8) * 5
            c = mixc(c, (150, 132, 112), min(0.35, edge * 0.35))
            px += bytes((clamp8(c[0]), clamp8(c[1]), clamp8(c[2]), 255))
    return png(size, size, px)

def bark_texture(size=512):
    """Rough brown bark with deep vertical furrows."""
    px = bytearray()
    for y in range(size):
        v = y / size
        for x in range(size):
            u = x / size
            n = fbm(u * 10, v * 3, 21, 5, 10, 3)
            furrow = abs(math.sin((u * 14 + fbm(u * 3, v * 2, 22, 3, 3, 2) * 1.5) * math.pi))
            plate = furrow ** 0.4
            c = mixc((44, 30, 20), (112, 84, 58), plate * 0.8 + (n - 0.5) * 0.6)
            if fbm(u * 20, v * 20, 23, 2, 20, 20) > 0.68:
                c = mixc(c, (96, 104, 70), 0.35)  # a bit of lichen
            px += bytes((clamp8(c[0]), clamp8(c[1]), clamp8(c[2]), 255))
    return png(size, size, px)

def rings_texture(size=512):
    """Sawn end grain: growth rings, pith, radial cracks and saw marks."""
    px = bytearray()
    for y in range(size):
        for x in range(size):
            dx = (x + 0.5) / size - 0.5
            dy = (y + 0.5) / size - 0.5
            r = math.hypot(dx, dy) * 2
            a = math.atan2(dy, dx)
            rr = r + fbm(math.cos(a) * 2 + 3, math.sin(a) * 2 + 3, 31, 3) * 0.06
            ring = 0.5 + 0.5 * math.cos(rr * 14 * math.pi * 2)
            late = ring ** 6
            c = mixc((226, 190, 140), (160, 112, 66), 0.25 + 0.6 * late + 0.25 * r)
            if r > 0.9:
                c = mixc((88, 60, 38), (60, 40, 26), (r - 0.9) * 10)  # bark rim
            saw = math.sin((x * 0.9 + y * 0.25) * 0.6) * 0.5 + 0.5
            c = mixc(c, (200, 168, 124), saw * 0.06)
            for ca in (0.7, 2.6, 4.4):
                da = abs(((a - ca + math.pi) % (2 * math.pi)) - math.pi)
                if da < 0.012 * (1 - r) + 0.004 and 0.08 < r < 0.85:
                    c = mixc(c, (60, 36, 20), 0.85)
            if r < 0.04:
                c = (120, 82, 50)
            px += bytes((clamp8(c[0]), clamp8(c[1]), clamp8(c[2]), 255))
    return png(size, size, px)

def solid_texture(rgb, size=16, noise=0.0, seed=41):
    px = bytearray()
    for y in range(size):
        for x in range(size):
            n = (fbm(x / 4, y / 4, seed, 2) - 0.5) * noise
            px += bytes((clamp8(rgb[0] * (1 + n)), clamp8(rgb[1] * (1 + n)), clamp8(rgb[2] * (1 + n)), 255))
    return png(size, size, px)

def grip_texture(size=256):
    """Black grip tape wound diagonally."""
    px = bytearray()
    for y in range(size):
        for x in range(size):
            band = ((x / size) * 6 + (y / size) * 10) % 1.0
            c = 26 + 18 * (1 if band < 0.08 else 0) + 6 * fbm(x / 8, y / 8, 51, 2)
            px += bytes((clamp8(c), clamp8(c), clamp8(c * 1.05), 255))
    return png(size, size, px)

# ---------------------------------------------------------------- skeleton
# name, parent, global head position (glTF: +Y up, the model faces +Z, its left side is +X)
BONES = [
    ("Hips", None, (0.0, 0.76, 0.0)),
    ("Spine", "Hips", (0.0, 0.95, 0.0)),
    ("Head", "Spine", (0.0, 1.27, 0.0)),
    ("LeftUpperArm", "Spine", (0.25, 1.13, 0.0)),
    ("LeftLowerArm", "LeftUpperArm", (0.30, 0.87, 0.0)),
    ("LeftHand", "LeftLowerArm", (0.31, 0.63, 0.0)),
    ("RightUpperArm", "Spine", (-0.25, 1.13, 0.0)),
    ("RightLowerArm", "RightUpperArm", (-0.30, 0.87, 0.0)),
    ("RightHand", "RightLowerArm", (-0.31, 0.63, 0.0)),
    ("LeftUpperLeg", "Hips", (0.10, 0.74, 0.0)),
    ("LeftLowerLeg", "LeftUpperLeg", (0.10, 0.40, 0.0)),
    ("RightUpperLeg", "Hips", (-0.10, 0.74, 0.0)),
    ("RightLowerLeg", "RightUpperLeg", (-0.10, 0.40, 0.0)),
]
BONE = {n: i for i, (n, _, _) in enumerate(BONES)}
POS = {n: p for (n, _, p) in BONES}

# ---------------------------------------------------------------- mesh building
WOOD, RINGS, EYE, IRIS, PUPIL, DARK, BAT, SHINE, BARK, TEETH, GRIP, CARVE, TONGUE = range(13)
prims = {}

def prim(mat):
    return prims.setdefault(mat, {"p": [], "n": [], "uv": [], "j": [], "i": []})

def add_vertex(d, p, n, uv, bone):
    d["p"].append(p)
    d["n"].append(n)
    d["uv"].append(uv)
    d["j"].append(BONE[bone])
    return len(d["p"]) - 1

def norm(v):
    l = math.sqrt(v[0] ** 2 + v[1] ** 2 + v[2] ** 2) or 1.0
    return (v[0] / l, v[1] / l, v[2] / l)

def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])

def sub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])

def grid(d, rows, cols, base):
    for r in range(rows):
        for s in range(cols):
            a = base + r * (cols + 1) + s
            b = a + cols + 1
            d["i"] += [a, a + 1, b, b, a + 1, b + 1]

def smooth_normals(d, base):
    """Recomputes normals of the vertices from base on from their triangles (for irregular surfaces)."""
    P = d["p"]
    acc = [[0.0, 0.0, 0.0] for _ in range(len(P) - base)]
    I = d["i"]
    for t in range(0, len(I), 3):
        a, b, c = I[t], I[t + 1], I[t + 2]
        if a < base:
            continue
        g = cross(sub(P[b], P[a]), sub(P[c], P[a]))
        for v in (a, b, c):
            for k in range(3):
                acc[v - base][k] += g[k]
    for i, n in enumerate(acc):
        old = d["n"][base + i]
        nn = norm(n)
        if nn[0] * old[0] + nn[1] * old[1] + nn[2] * old[2] < 0:
            nn = (-nn[0], -nn[1], -nn[2])
        d["n"][base + i] = nn

# ---- the log: irregular split log, a little fatter in the middle, the face area slightly carved flat
LOG_R = 0.245

def log_radius(theta, y):
    n = fbm(math.cos(theta) * 1.6 + 5, y * 3.0 + math.sin(theta) * 1.6, 61, 3) - 0.5
    bulge = 0.025 * math.sin((y - 0.7) / 1.25 * math.pi)
    face = 0.0
    front = math.cos(theta)
    if front > 0.55 and 1.33 < y < 1.86:
        face = -0.022 * ((front - 0.55) / 0.45) * min(1.0, (y - 1.33) / 0.05, (1.86 - y) / 0.05)
    return LOG_R * (1 + 0.07 * n + bulge) + face

def log_segment(y0, y1, bone, top_round=False, segs=72, rings=36):
    d = prim(WOOD)
    base = len(d["p"])
    tops = []
    for r in range(rings + 1):
        t = r / rings
        y = y0 + (y1 - y0) * t
        shrink, dy = 1.0, 0.0
        if top_round:  # sanded, rounded top edge
            edge = max(0.0, (t - 0.88) / 0.12)
            shrink = 1 - 0.08 * edge * edge
            dy = -0.012 * edge * edge
        for s in range(segs + 1):
            th = 2 * math.pi * s / segs
            rad = log_radius(th, y) * shrink
            add_vertex(d, (math.sin(th) * rad, y + dy, math.cos(th) * rad), (math.sin(th), 0.0, math.cos(th)), (s / segs, 1 - (y - 0.7) / 1.25), bone)
    grid(d, rings, segs, base)
    smooth_normals(d, base)
    for (y, up, shrink, dy) in ((y0, False, 1.0, 0.0), (y1, True, 0.92 if top_round else 1.0, -0.012 if top_round else 0.0)):
        c = prim(RINGS)
        cb = len(c["p"])
        add_vertex(c, (0, y + dy, 0), (0, 1 if up else -1, 0), (0.5, 0.5), bone)
        for s in range(segs + 1):
            th = 2 * math.pi * s / segs
            rad = log_radius(th, y) * shrink
            add_vertex(c, (math.sin(th) * rad, y + dy, math.cos(th) * rad), (0, 1 if up else -1, 0),
                       (0.5 + 0.5 * math.sin(th) * rad / LOG_R, 0.5 + 0.5 * math.cos(th) * rad / LOG_R), bone)
        for s in range(segs):
            c["i"] += [cb, cb + 1 + s, cb + 2 + s] if up else [cb, cb + 2 + s, cb + 1 + s]

def bark_patch(th0, th1, y0, y1, bone, seed, segs=24, rows=10):
    """Remnant of bark on the log: a raised, ragged-edged sheet following the surface."""
    d = prim(BARK)
    for s in range(segs):
        for r in range(rows):
            u0, u1 = s / segs, (s + 1) / segs
            v0, v1 = r / rows, (r + 1) / rows
            # ragged outline: drop cells near the edge where the noise says so
            cu, cv = (u0 + u1) / 2, (v0 + v1) / 2
            edge = min(cu, 1 - cu, cv, 1 - cv)
            if edge < 0.25 and fbm(cu * 5, cv * 5, seed, 2) > 0.35 + edge * 2.2:
                continue
            quad = []
            for (uu, vv) in ((u0, v0), (u1, v0), (u0, v1), (u1, v1)):
                th = th0 + (th1 - th0) * uu
                y = y0 + (y1 - y0) * vv
                rad = log_radius(th, y) + 0.008 + 0.004 * fbm(uu * 8, vv * 8, seed + 1, 2)
                p = (math.sin(th) * rad, y, math.cos(th) * rad)
                quad.append(add_vertex(d, p, (math.sin(th), 0.0, math.cos(th)), (uu * (th1 - th0) / 1.2, vv * (y1 - y0) * 2), bone))
            a, b, c, e = quad
            d["i"] += [a, b, c, c, b, e]

def lathe(a, b, profile, mat, bone, segs=20, uv_scale=1.0, bend=None):
    """Surface of revolution from a to b; profile is a list of (t, radius) with t in 0..1 along the axis.
    bend(t) -> (dx, dy, dz) optionally offsets the axis (for gently curved branches)."""
    d = prim(mat)
    axis = sub(b, a)
    length = math.sqrt(sum(x * x for x in axis))
    w = norm(axis)
    up = (0, 0, 1) if abs(w[2]) < 0.9 else (1, 0, 0)
    u = norm(cross(w, up))
    v = cross(w, u)
    base = len(d["p"])
    for (t, rad) in profile:
        off = bend(t) if bend else (0.0, 0.0, 0.0)
        for s in range(segs + 1):
            th = 2 * math.pi * s / segs
            dirv = tuple(math.cos(th) * u[i] + math.sin(th) * v[i] for i in range(3))
            p = tuple(a[i] + w[i] * length * t + off[i] + dirv[i] * rad for i in range(3))
            add_vertex(d, p, dirv, (s / segs * uv_scale, t * length * 2 * uv_scale), bone)
    grid(d, len(profile) - 1, segs, base)
    smooth_normals(d, base)

def capsule_profile(ra, rb, n_cap=5, n_mid=8, knots=()):
    """Profile for a rounded stick from radius ra to rb, optional knots [(t, extra_radius, width)]."""
    prof = []
    for k in range(n_cap + 1):
        ang = -math.pi / 2 + (math.pi / 2) * k / n_cap
        prof.append(((math.sin(ang) + 1) * 0.04, max(0.0005, math.cos(ang) * ra)))
    for k in range(1, n_mid):
        t = 0.04 + 0.92 * k / n_mid
        r = ra + (rb - ra) * t
        for (kt, kr, kw) in knots:
            r += kr * max(0.0, 1 - abs(t - kt) / kw) ** 2
        prof.append((t, r))
    for k in range(n_cap + 1):
        ang = (math.pi / 2) * k / n_cap
        prof.append((0.96 + math.sin(ang) * 0.04, max(0.0005, math.cos(ang) * rb)))
    return prof

def branch(a, b, ra, rb, mat, bone, segs=16, knots=(), sway=0.012, seed=1):
    axis = sub(b, a)
    w = norm(axis)
    side = norm(cross(w, (0, 0, 1) if abs(w[2]) < 0.9 else (1, 0, 0)))
    def bend(t):
        k = math.sin(t * math.pi) * sway * (fbm(t * 3, 0.5, seed, 2) * 2 - 0.6)
        return (side[0] * k, side[1] * k, side[2] * k)
    lathe(a, b, capsule_profile(ra, rb, knots=knots), mat, bone, segs, 0.25, bend)

def blob(c, r, mat, bone, segs=24, rings=14, rot=0.0, phi0=0.0, phi1=math.pi, yaw=0.0):
    """Ellipsoid (or a slice of it from phi0 to phi1, measured from the top) centred at c, rolled by rot
    around Z and turned by yaw around Y."""
    d = prim(mat)
    base = len(d["p"])
    cr, sr = math.cos(rot), math.sin(rot)
    cy_, sy_ = math.cos(yaw), math.sin(yaw)
    for i in range(rings + 1):
        phi = phi0 + (phi1 - phi0) * i / rings
        for s in range(segs + 1):
            th = 2 * math.pi * s / segs
            nx, ny, nz = math.sin(phi) * math.sin(th), math.cos(phi), math.sin(phi) * math.cos(th)
            x, y, z = nx * r[0], ny * r[1], nz * r[2]
            n = norm((nx / r[0], ny / r[1], nz / r[2]))
            x, y = x * cr - y * sr, x * sr + y * cr
            n = (n[0] * cr - n[1] * sr, n[0] * sr + n[1] * cr, n[2])
            x, z = x * cy_ + z * sy_, -x * sy_ + z * cy_
            n = (n[0] * cy_ + n[2] * sy_, n[1], -n[0] * sy_ + n[2] * cy_)
            add_vertex(d, (c[0] + x, c[1] + y, c[2] + z), n, (s / segs * 0.2 + 0.4, i / rings * 0.2 + 0.4), bone)
    grid(d, rings, segs, base)

def on_face(x, y, out):
    """Point on the front of the head log at (x, y), pushed out by `out` along the surface normal."""
    th = math.asin(max(-1.0, min(1.0, x / LOG_R)))
    rad = log_radius(th, y)
    return (math.sin(th) * (rad + out), y, math.cos(th) * (rad + out))

def face_yaw(x):
    return math.asin(max(-1.0, min(1.0, x / LOG_R)))

# ---------------------------------------------------------------- the figure
# body log (Spine) and head log (Head): one log split at the neck so the head can turn seamlessly
log_segment(0.70, 1.255, "Spine")
log_segment(1.255, 1.93, "Head", top_round=True)
# hidden neck plug: when the head tilts, the gap shows wood instead of bright end grain
lathe((0.0, 1.17, 0.0), (0.0, 1.30, 0.0), [(0, LOG_R * 0.93), (1, LOG_R * 0.93)], WOOD, "Spine", 48)

# bark left on the back and the lower sides, a knot on the left flank
bark_patch(math.radians(120), math.radians(250), 0.70, 0.98, "Spine", 71)
bark_patch(math.radians(200), math.radians(290), 1.30, 1.55, "Head", 72, segs=16, rows=8)
bark_patch(math.radians(70), math.radians(110), 0.72, 0.84, "Spine", 73, segs=10, rows=5)
blob((LOG_R * 0.97, 1.05, 0.05), (0.03, 0.04, 0.03), BARK, "Spine")
blob((LOG_R * 0.97 + 0.012, 1.05, 0.05), (0.02, 0.028, 0.022), CARVE, "Spine")

# ---- face
for side in (1, -1):
    ex = 0.098 * side
    yaw = face_yaw(ex)
    # carved socket (dark rim), the glossy eyeball, iris, pupil and two highlights
    blob(on_face(ex, 1.635, -0.024), (0.084, 0.098, 0.03), CARVE, "Head", yaw=yaw)
    blob(on_face(ex, 1.635, -0.012), (0.076, 0.09, 0.034), EYE, "Head", segs=32, rings=18, yaw=yaw)
    blob(on_face(ex * 0.93, 1.622, 0.017), (0.038, 0.043, 0.012), IRIS, "Head", yaw=yaw)
    blob(on_face(ex * 0.93, 1.622, 0.025), (0.022, 0.025, 0.008), PUPIL, "Head", yaw=yaw)
    blob(on_face(ex * 0.86 + 0.012 * side, 1.642, 0.031), (0.009, 0.009, 0.004), SHINE, "Head", yaw=yaw)
    blob(on_face(ex * 1.0 - 0.012 * side, 1.608, 0.029), (0.005, 0.005, 0.003), SHINE, "Head", yaw=yaw)
    # carved upper lid over the top of the eye
    blob(on_face(ex, 1.655, -0.004), (0.084, 0.078, 0.042), WOOD, "Head", phi0=0.0, phi1=math.pi * 0.36, yaw=yaw)
    # lower lid ridge
    blob(on_face(ex, 1.552, -0.012), (0.07, 0.014, 0.022), WOOD, "Head", yaw=yaw)
    # brow: a raised carved ridge, angled up towards the middle
    blob(on_face(ex * 1.04, 1.778, 0.002), (0.092, 0.024, 0.03), WOOD, "Head", rot=0.2 * side, yaw=yaw)
    blob(on_face(ex * 1.04, 1.768, -0.004), (0.094, 0.018, 0.03), CARVE, "Head", rot=0.2 * side, yaw=yaw)
    # nostril
    blob(on_face(0.02 * side, 1.497, 0.03), (0.011, 0.007, 0.01), DARK, "Head")
# nose: a carved bump with a bridge
blob(on_face(0.0, 1.525, -0.004), (0.05, 0.058, 0.052), WOOD, "Head")
blob(on_face(0.0, 1.58, -0.012), (0.026, 0.05, 0.03), WOOD, "Head")
# open mouth: dark cavity, carved lips, a row of single teeth on top and two below, a tongue
blob(on_face(0.0, 1.40, -0.016), (0.125, 0.056, 0.03), DARK, "Head", segs=32)
blob(on_face(0.0, 1.383, -0.004), (0.07, 0.022, 0.02), TONGUE, "Head")  # tongue
for k in range(-4, 5):
    x = k * 0.024
    yy = 1.436 - abs(k) * 0.0035
    blob(on_face(x, yy, -0.004), (0.0105, 0.017, 0.01), TEETH, "Head", segs=10, rings=8, yaw=face_yaw(x))
for x in (-0.05, 0.05):
    blob(on_face(x, 1.362, -0.006), (0.011, 0.014, 0.009), TEETH, "Head", segs=10, rings=8, yaw=face_yaw(x))
for (yy, ry, rot_k) in ((1.452, 0.016, 1), (1.346, 0.018, -1)):
    for k in range(-6, 7):
        x = k * 0.0215
        bulge = 1 - (k / 7.0) ** 2
        blob(on_face(x, yy - rot_k * (1 - bulge) * 0.02, 0.002), (0.016, ry * (0.6 + 0.4 * bulge), 0.016), WOOD, "Head", segs=10, rings=8, yaw=face_yaw(x))
# ears: two small carved knobs on the sides
for side in (1, -1):
    blob((LOG_R * side * 1.02, 1.6, -0.01), (0.022, 0.045, 0.03), WOOD, "Head")
    blob((LOG_R * side * 1.04, 1.6, -0.005), (0.01, 0.026, 0.016), CARVE, "Head")

# ---- arms: bent branches with knots, a twig stub, four-finger hands
def hand(side, n, wrist, holding):
    bone = n + "LowerArm"
    palm = (wrist[0], wrist[1] - 0.045, wrist[2] + 0.005)
    blob(palm, (0.042, 0.052, 0.03), WOOD, bone, yaw=0.0)
    for f in range(4):
        fx = palm[0] + side * 0.0 + (f - 1.5) * 0.018 * (1 if side > 0 else -1)
        root = (fx, palm[1] - 0.045, palm[2] + 0.006)
        if holding:
            mid_ = (fx, root[1] - 0.022, root[2] + 0.03)
            tip = (fx, root[1] - 0.004, root[2] + 0.05)
        else:
            mid_ = (fx, root[1] - 0.035, root[2] + 0.008)
            tip = (fx, root[1] - 0.062, root[2] + 0.022)
        branch(root, mid_, 0.0105, 0.0095, WOOD, bone, segs=10, sway=0.0)
        branch(mid_, tip, 0.0095, 0.0085, WOOD, bone, segs=10, sway=0.0)
        blob(mid_, (0.011, 0.011, 0.011), WOOD, bone, segs=10, rings=8)
    thumb_root = (palm[0] - side * 0.035, palm[1] + 0.005, palm[2] + 0.02)
    thumb_tip = (palm[0] - side * 0.04, palm[1] - 0.04, palm[2] + 0.05) if holding else (palm[0] - side * 0.055, palm[1] - 0.035, palm[2] + 0.03)
    branch(thumb_root, thumb_tip, 0.012, 0.0095, WOOD, bone, segs=10, sway=0.0)

for side, n in ((1, "Left"), (-1, "Right")):
    sh = (0.215 * side, 1.13, 0.0)
    el = (0.30 * side, 0.87, 0.01)
    wr = (0.31 * side, 0.66, 0.03)
    blob(sh, (0.05, 0.05, 0.05), WOOD, n + "UpperArm")
    branch(sh, el, 0.044, 0.038, WOOD, n + "UpperArm", knots=((0.45, 0.009, 0.12),), seed=3 + side)
    blob(el, (0.044, 0.046, 0.044), WOOD, n + "LowerArm")
    branch(el, wr, 0.038, 0.032, WOOD, n + "LowerArm", knots=((0.6, 0.007, 0.1),), seed=5 + side)
    # a cut-off twig on the upper arm
    tw0 = (sh[0] + (el[0] - sh[0]) * 0.55, sh[1] + (el[1] - sh[1]) * 0.55, 0.0)
    tw1 = (tw0[0] + 0.05 * side, tw0[1] + 0.035, tw0[2] - 0.02)
    branch(tw0, tw1, 0.014, 0.011, WOOD, n + "UpperArm", segs=10, sway=0.0)
    blob(tw1, (0.011, 0.011, 0.011), RINGS, n + "UpperArm", segs=10, rings=6)
    hand(side, n, wr, holding=(side < 0))
    # legs: sticks with knee knots and carved feet
    hip = (0.10 * side, 0.74, 0.0)
    kn = (0.105 * side, 0.40, 0.012)
    an = (0.105 * side, 0.09, 0.0)
    blob(hip, (0.065, 0.06, 0.065), WOOD, n + "UpperLeg")
    branch(hip, kn, 0.06, 0.052, WOOD, n + "UpperLeg", knots=((0.35, 0.008, 0.12),), seed=7 + side)
    blob(kn, (0.062, 0.06, 0.062), WOOD, n + "LowerLeg")
    branch(kn, an, 0.052, 0.046, WOOD, n + "LowerLeg", seed=9 + side)
    foot_c = (an[0] + 0.005 * side, 0.045, 0.05)
    blob(foot_c, (0.078, 0.046, 0.118), WOOD, n + "LowerLeg", segs=28, phi0=0.0, phi1=math.pi * 0.62)
    blob((foot_c[0], 0.018, foot_c[2]), (0.074, 0.018, 0.112), CARVE, n + "LowerLeg", segs=28)
    for t in range(3):
        tx = foot_c[0] + (t - 1) * 0.028
        blob((tx, 0.04, foot_c[2] + 0.1), (0.016, 0.018, 0.022), WOOD, n + "LowerLeg", segs=10, rings=8)

# ---- the baseball bat in the right hand: knob, taped handle, flare and barrel, a rounded end
grip_top = (-0.31, 0.665, 0.065)
tip = (-0.34, 0.03, 0.42)
axis = norm(sub(tip, grip_top))
start = tuple(grip_top[i] - axis[i] * 0.05 for i in range(3))
L = math.sqrt(sum(x * x for x in sub(tip, start)))
bat = [(0.0, 0.001), (0.004, 0.022), (0.012, 0.03), (0.024, 0.03), (0.034, 0.02), (0.045, 0.017)]
for k in range(1, 17):
    t = 0.045 + 0.955 * k / 16
    flare = max(0.0, (t - 0.38) / 0.4)
    flare = flare * flare * (3 - 2 * flare)
    bat.append((t, 0.017 + 0.038 * flare))
bat += [(0.985, 0.052), (0.995, 0.04), (1.0, 0.001)]
lathe(start, tip, bat, BAT, "RightLowerArm", 28, 0.6)
lathe(start, tip, [(0.05, 0.0185), (0.07, 0.019), (0.30, 0.0192), (0.33, 0.0186)], GRIP, "RightLowerArm", 24, 2.0)
# a few dents on the barrel
for k in range(5):
    t = 0.75 + k * 0.045
    p = tuple(start[i] + axis[i] * L * t for i in range(3))
    off = norm(cross(axis, (0, 1, 0)))
    blob(tuple(p[i] + off[i] * 0.049 * (1 if k % 2 else -1) for i in range(3)), (0.006, 0.006, 0.006), CARVE, "RightLowerArm", segs=8, rings=6)

# ---------------------------------------------------------------- glTF assembly
blob_bytes = bytearray()
views = []
accessors = []

def view(data, target=None):
    while len(blob_bytes) % 4:
        blob_bytes.append(0)
    off = len(blob_bytes)
    blob_bytes.extend(data)
    v = {"buffer": 0, "byteOffset": off, "byteLength": len(data)}
    if target:
        v["target"] = target
    views.append(v)
    return len(views) - 1

def accessor(fmt, comp, typ, rows, target=34962, minmax=False):
    flat = [x for r in rows for x in (r if isinstance(r, (tuple, list)) else (r,))]
    data = struct.pack("<%d%s" % (len(flat), fmt), *flat)
    a = {"bufferView": view(data, target), "componentType": comp, "count": len(rows), "type": typ}
    if minmax:
        a["min"] = [min(r[i] for r in rows) for i in range(3)]
        a["max"] = [max(r[i] for r in rows) for i in range(3)]
    accessors.append(a)
    return len(accessors) - 1

images = [wood_texture(), rings_texture(), bark_texture(), grip_texture()]
image_defs = [{"bufferView": view(img), "mimeType": "image/png"} for img in images]

def mat(name, factor, tex=None):
    m = {"name": name, "pbrMetallicRoughness": {"baseColorFactor": factor, "metallicFactor": 0.0, "roughnessFactor": 0.9}}
    if tex is not None:
        m["pbrMetallicRoughness"]["baseColorTexture"] = {"index": tex}
    return m

materials = [
    mat("wood", [1, 1, 1, 1], 0),
    mat("end_grain", [1, 1, 1, 1], 1),
    mat("eye_white", [0.96, 0.95, 0.92, 1]),
    mat("iris", [0.22, 0.12, 0.05, 1]),
    mat("pupil", [0.01, 0.01, 0.01, 1]),
    mat("mouth", [0.06, 0.025, 0.015, 1]),
    mat("bat", [0.78, 0.62, 0.46, 1], 0),
    mat("shine", [1, 1, 1, 1]),
    mat("bark", [1, 1, 1, 1], 2),
    mat("teeth", [0.93, 0.9, 0.8, 1]),
    mat("grip", [1, 1, 1, 1], 3),
    mat("carved", [0.42, 0.27, 0.15, 1], 0),
    mat("tongue", [0.55, 0.2, 0.18, 1]),
]

def fix_winding(d):
    """Every triangle wound counter-clockwise as seen from outside (matching its vertex normals)."""
    P, N, I = d["p"], d["n"], d["i"]
    for t in range(0, len(I), 3):
        a, b, c = I[t], I[t + 1], I[t + 2]
        e1 = tuple(P[b][k] - P[a][k] for k in range(3))
        e2 = tuple(P[c][k] - P[a][k] for k in range(3))
        g = cross(e1, e2)
        n = tuple(N[a][k] + N[b][k] + N[c][k] for k in range(3))
        if g[0] * n[0] + g[1] * n[1] + g[2] * n[2] < 0:
            I[t + 1], I[t + 2] = c, b

primitives = []
for m in sorted(prims):
    d = prims[m]
    fix_winding(d)
    primitives.append({
        "attributes": {
            "POSITION": accessor("f", 5126, "VEC3", d["p"], minmax=True),
            "NORMAL": accessor("f", 5126, "VEC3", d["n"]),
            "TEXCOORD_0": accessor("f", 5126, "VEC2", d["uv"]),
            "JOINTS_0": accessor("H", 5123, "VEC4", [(j, 0, 0, 0) for j in d["j"]]),
            "WEIGHTS_0": accessor("f", 5126, "VEC4", [(1.0, 0.0, 0.0, 0.0)] * len(d["j"])),
        },
        "indices": accessor("I", 5125, "SCALAR", d["i"], target=34963),
        "material": m,
    })

nodes = []
for name, parent, p in BONES:
    pp = POS[parent] if parent else (0, 0, 0)
    nodes.append({"name": name, "translation": [p[0] - pp[0], p[1] - pp[1], p[2] - pp[2]], "children": []})
for i, (name, parent, _) in enumerate(BONES):
    if parent:
        nodes[BONE[parent]]["children"].append(i)
for n in nodes:
    if not n["children"]:
        del n["children"]
mesh_node = len(nodes)
nodes.append({"name": "TungTungTungSahur", "mesh": 0, "skin": 0})

ibm = []
for name, _, p in BONES:
    ibm.append((1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, -p[0], -p[1], -p[2], 1))
ibm_acc = accessor("f", 5126, "MAT4", ibm, target=None)

gltf = {
    "asset": {"version": "2.0", "generator": "HookVisuals tung_model.py"},
    "scene": 0,
    "scenes": [{"nodes": [0, mesh_node]}],
    "nodes": nodes,
    "meshes": [{"name": "TungTungTungSahur", "primitives": primitives}],
    "skins": [{"joints": list(range(len(BONES))), "inverseBindMatrices": ibm_acc, "skeleton": 0}],
    "materials": materials,
    "samplers": [{"magFilter": 9729, "minFilter": 9987, "wrapS": 10497, "wrapT": 10497}],
    "textures": [{"source": i, "sampler": 0} for i in range(4)],
    "images": image_defs,
    "accessors": accessors,
    "bufferViews": views,
    "buffers": [{"byteLength": 0}],
}
while len(blob_bytes) % 4:
    blob_bytes.append(0)
gltf["buffers"][0]["byteLength"] = len(blob_bytes)
js = json.dumps(gltf, separators=(",", ":")).encode()
while len(js) % 4:
    js += b" "
out = struct.pack("<III", 0x46546C67, 2, 12 + 8 + len(js) + 8 + len(blob_bytes))
out += struct.pack("<II", len(js), 0x4E4F534A) + js
out += struct.pack("<II", len(blob_bytes), 0x004E4942) + bytes(blob_bytes)
with open(sys.argv[1] if len(sys.argv) > 1 else "tung.glb", "wb") as f:
    f.write(out)
print("vertices", sum(len(d["p"]) for d in prims.values()), "triangles", sum(len(d["i"]) for d in prims.values()) // 3, "bytes", len(out))
