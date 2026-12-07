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
    knots = [(0.03, 0.66, 0.018), (0.985, 0.74, 0.012), (0.06, 0.8, 0.008), (0.52, 0.6, 0.014)]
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
            lines = math.sin((du * 38 + warp * 40 + fbm(du * 6, v * 0.8, 12, 2, 6, 0) * 2.5) * math.pi * 2)
            late = max(0.0, lines) ** 3            # dark latewood lines
            cloud = fbm(du * 8, v * 3, 13, 4, 8, 0)
            pore = 1.0 if _h(int(du * size * 1.3), int(v * size * 0.18), 14) > 0.985 else 0.0
            ray = 1.0 if (_h(int(du * 220), int(v * 40), 15) > 0.993) else 0.0
            check = 0.0
            cv = fbm(du * 2, v * 0.5, 16, 2, 2, 0)
            if abs(((du * 5 + cv * 0.6) % 1.0) - 0.5) < 0.0035 and fbm(du * 4, v * 6, 17, 2, 4, 0) > 0.58:
                check = 1.0
            base = (214, 128, 60)
            dark = (172, 94, 40)
            c = mixc(base, dark, 0.12 + 0.32 * late + 0.22 * (cloud - 0.5))
            c = mixc(c, (240, 170, 105), ray * 0.4)
            c = mixc(c, (120, 80, 46), pore * 0.6)
            if k > 0:
                ring = 0.5 + 0.5 * math.sin(k * 26)
                c = mixc(c, mixc((96, 58, 30), (64, 36, 18), ring), min(1.0, k * 1.3))
            c = mixc(c, (70, 44, 24), check * 0.85)
            # weathering: a touch greyer and darker towards the top and bottom of the log
            edge = max(0.0, abs(v - 0.5) * 2 - 0.8) * 5
            c = mixc(c, (190, 112, 52), min(0.3, edge * 0.3))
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
    ("Hips", None, (0.0, 0.84, 0.0)),
    ("Spine", "Hips", (0.0, 1.0, 0.0)),
    ("Head", "Spine", (0.0, 1.3, 0.0)),
    ("LeftUpperArm", "Spine", (0.205, 1.34, 0.0)),
    ("LeftLowerArm", "LeftUpperArm", (0.3, 1.05, 0.0)),
    ("LeftHand", "LeftLowerArm", (0.335, 0.84, 0.02)),
    ("RightUpperArm", "Spine", (-0.205, 1.34, 0.0)),
    ("RightLowerArm", "RightUpperArm", (-0.3, 1.05, 0.0)),
    ("RightHand", "RightLowerArm", (-0.335, 0.84, 0.02)),
    ("LeftUpperLeg", "Hips", (0.088, 0.84, 0.0)),
    ("LeftLowerLeg", "LeftUpperLeg", (0.09, 0.56, 0.0)),
    ("RightUpperLeg", "Hips", (-0.088, 0.84, 0.0)),
    ("RightLowerLeg", "RightUpperLeg", (-0.09, 0.56, 0.0)),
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
LOG_R = 0.21

def log_radius(theta, y):
    n = fbm(math.cos(theta) * 1.6 + 5, y * 3.0 + math.sin(theta) * 1.6, 61, 3) - 0.5
    face = 0.0
    front = math.cos(theta)
    if front > 0.5 and 1.36 < y < 1.86:
        face = -0.012 * ((front - 0.5) / 0.5) * min(1.0, (y - 1.36) / 0.06, (1.86 - y) / 0.06)
    # fine vertical grain cracks
    f = (theta / (2 * math.pi) * 40 + fbm(y * 2, theta, 62, 2) * 3) % 1.0
    crack = math.exp(-((f - 0.5) / 0.03) ** 2) * (fbm(theta * 3, y * 4, 63, 2) > 0.55)
    if front > 0.6 and 1.38 < y < 1.84:
        crack = 0.0
    return LOG_R * (1 + 0.012 * n) + face - 0.0025 * crack

def log_segment(y0, y1, bone, top_round=False, segs=72, rings=36, split=None, upper=None):
    d = prim(WOOD)
    base = len(d["p"])
    tops = []
    for r in range(rings + 1):
        t = r / rings
        y = y0 + (y1 - y0) * t
        shrink, dy = 1.0, 0.0
        if top_round:  # sanded, rounded top edge
            edge = max(0.0, (t - 0.9) / 0.1)
            shrink = 1 - 0.07 * edge * edge
            dy = -0.01 * edge * edge
        elif t < 0.08 and y0 < 0.9:  # and a softly rounded bottom edge
            edge = (0.08 - t) / 0.08
            shrink = 1 - 0.06 * edge * edge
            dy = 0.008 * edge * edge
        for s in range(segs + 1):
            th = 2 * math.pi * s / segs
            rad = log_radius(th, y) * shrink
            add_vertex(d, (math.sin(th) * rad, y + dy, math.cos(th) * rad), (math.sin(th), 0.0, math.cos(th)), (s / segs, 1 - (y - 0.7) / 1.25), upper if split is not None and y >= split else bone)
    grid(d, rings, segs, base)
    smooth_normals(d, base)
    for (y, up, shrink, dy) in ((y0, False, 0.94 if y0 < 0.9 else 1.0, 0.008 if y0 < 0.9 else 0.0), (y1, True, 0.93 if top_round else 1.0, -0.01 if top_round else 0.0)):
        c = prim(RINGS)
        cb = len(c["p"])
        cap_bone = upper if split is not None and up else bone
        add_vertex(c, (0, y + dy, 0), (0, 1 if up else -1, 0), (0.5, 0.5), cap_bone)
        for s in range(segs + 1):
            th = 2 * math.pi * s / segs
            rad = log_radius(th, y) * shrink
            add_vertex(c, (math.sin(th) * rad, y + dy, math.cos(th) * rad), (0, 1 if up else -1, 0),
                       (0.5 + 0.5 * math.sin(th) * rad / LOG_R, 0.5 + 0.5 * math.cos(th) * rad / LOG_R), cap_bone)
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

def blob(c, r, mat, bone, segs=16, rings=10, rot=0.0, phi0=0.0, phi1=math.pi, yaw=0.0):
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
# The reference: a tall smooth orange log (flat top, rounded edges), two huge bulging eyes in thick round lids,
# a bulbous nose, a wide closed smile with full cheeks, long thin wooden arms with relaxed hands, long thin legs
# with knees, and bare rounded wooden feet. Everything is the same warm orange wood.
def torus(c, R, r, yaw, mat, bone, segs=22, tube=12, pitch=0.0):
    """A ring around the axis pointing out of the face (yaw around Y, pitch up/down)."""
    d = prim(mat)
    base = len(d["p"])
    f = (math.sin(yaw) * math.cos(pitch), math.sin(pitch), math.cos(yaw) * math.cos(pitch))
    u = norm(cross((0, 1, 0), f))
    v = cross(f, u)
    for i in range(segs + 1):
        a = 2 * math.pi * i / segs
        ring = tuple(math.cos(a) * u[k] + math.sin(a) * v[k] for k in range(3))
        for j in range(tube + 1):
            b = 2 * math.pi * j / tube
            n = tuple(math.cos(b) * ring[k] + math.sin(b) * f[k] for k in range(3))
            p = tuple(c[k] + ring[k] * R + n[k] * r for k in range(3))
            add_vertex(d, p, n, (i / segs * 0.2 + 0.4, j / tube * 0.2 + 0.4), bone)
    grid(d, segs, tube, base)

# one piece of wood (no seam); the part above the shoulders follows the head bone
log_segment(0.81, 1.95, "Spine", top_round=True, segs=80, rings=46, split=1.3, upper="Head")
lathe((0.0, 1.22, 0.0), (0.0, 1.36, 0.0), [(0, LOG_R * 0.95), (1, LOG_R * 0.95)], WOOD, "Spine", 48)

F = "Head"
EY = 1.675
for side in (1, -1):
    ex = 0.094 * side
    yaw = face_yaw(ex) * 0.8
    # soft socket shadow, then the big round eyeball bulging out
    eye = on_face(ex, EY, 0.012)
    blob(eye, (0.066, 0.064, 0.05), EYE, F, segs=22, rings=12, yaw=yaw)
    front = lambda dx, dy, out: (eye[0] + math.sin(yaw) * out + dx * math.cos(yaw), eye[1] + dy, eye[2] + math.cos(yaw) * out - dx * math.sin(yaw))
    # looking straight ahead: brown iris, black pupil, a white glint
    blob(front(-0.006 * side, -0.004, 0.045), (0.031, 0.031, 0.008), IRIS, F, segs=28, rings=12, yaw=yaw)
    blob(front(-0.006 * side, -0.004, 0.05), (0.016, 0.016, 0.005), PUPIL, F, segs=14, yaw=yaw)
    blob(front(0.004 * side, 0.008, 0.053), (0.006, 0.006, 0.003), SHINE, F, yaw=yaw)
    # the thick round lid all around the eye, heavier on top
    torus(on_face(ex, EY, 0.008), 0.077, 0.014, yaw, WOOD, F, segs=22, tube=8, pitch=0.05)
    blob(on_face(ex, EY + 0.05, 0.012), (0.072, 0.022, 0.034), WOOD, F, segs=22, rings=14, phi0=0.0, phi1=math.pi * 0.5, yaw=yaw)
    # second, softer ring of the lower lid / eye bag
    torus(on_face(ex, EY - 0.008, -0.002), 0.092, 0.011, yaw, WOOD, F, segs=28, tube=8)
    # brow: a soft wooden ridge arching over the lid
    for k in range(15):
        t = k / 14.0
        bx = ex + (t - 0.5) * 0.15
        by = 1.785 + 0.014 * math.sin(t * math.pi) - 0.008 * (t - 0.5) * side
        thick = 0.6 + 0.4 * math.sin(t * math.pi)
        blob(on_face(bx, by, 0.002), (0.016, 0.011 * thick, 0.012 * thick), WOOD, F, segs=10, rings=6, yaw=face_yaw(bx))
    # full round cheek under the eye
    blob(on_face(0.118 * side, 1.55, -0.006), (0.062, 0.05, 0.02), WOOD, F, segs=22, rings=12, yaw=face_yaw(0.118 * side))

# nose: narrow bridge between the eyes, a big round tip, nostril wings
blob(on_face(0.0, 1.64, 0.012), (0.024, 0.075, 0.026), WOOD, F, segs=14)
blob(on_face(0.0, 1.565, 0.034), (0.03, 0.04, 0.034), WOOD, F, segs=14)
blob(on_face(0.0, 1.528, 0.058), (0.043, 0.039, 0.04), WOOD, F, segs=22, rings=12)
for side in (1, -1):
    blob(on_face(0.04 * side, 1.522, 0.03), (0.022, 0.022, 0.024), WOOD, F)
    blob(on_face(0.02 * side, 1.505, 0.058), (0.009, 0.005, 0.007), CARVE, F)
    # smile line from the nose wing down to the mouth corner

# mouth: a wide closed smile, dark line, a full lower lip, round corners; a soft chin
def smile_y(x):
    return 1.44 + 3.0 * x * x
for k in range(-8, 9):
    x = k * 0.017
    yaw = face_yaw(x)
    y = smile_y(x)
    w = 1 - (k / 9.0) ** 2
    blob(on_face(x, y, 0.003), (0.017, 0.004 + 0.003 * w, 0.005), DARK, F, segs=10, rings=6, yaw=yaw)
    blob(on_face(x, y - 0.018, 0.0), (0.019, 0.014 * (0.3 + 0.7 * w), 0.014 * (0.4 + 0.6 * w)), WOOD, F, segs=12, rings=8, yaw=yaw)
for side in (1, -1):
    blob(on_face(0.146 * side, smile_y(0.146) + 0.004, 0.004), (0.013, 0.016, 0.012), WOOD, F, yaw=face_yaw(0.146 * side))
blob(on_face(0.0, 1.39, -0.004), (0.06, 0.022, 0.016), WOOD, F, segs=28)

# arms: thin smooth wooden arms hanging a little outwards, relaxed open hands
def hand(side, n, wrist):
    bone = n + "LowerArm"
    palm = (wrist[0] + 0.004 * side, wrist[1] - 0.05, wrist[2] + 0.004)
    blob(palm, (0.022, 0.055, 0.036), WOOD, bone, segs=14)
    for f in range(4):
        fz = palm[2] + (f - 1.5) * 0.016
        root = (palm[0] + 0.002 * side, palm[1] - 0.045, fz)
        mid_ = (root[0] + 0.004 * side, root[1] - 0.03, fz + 0.004)
        tip = (mid_[0] - 0.008 * side, mid_[1] - 0.022, fz + 0.012)
        r = 0.0085 if f in (1, 2) else 0.0075
        branch(root, mid_, r, r * 0.92, WOOD, bone, segs=7, sway=0.0)
        branch(mid_, tip, r * 0.92, r * 0.8, WOOD, bone, segs=7, sway=0.0)
    t_root = (palm[0] - 0.01 * side, palm[1] + 0.005, palm[2] + 0.028)
    t_tip = (palm[0] - 0.014 * side, palm[1] - 0.045, palm[2] + 0.048)
    branch(t_root, t_tip, 0.01, 0.008, WOOD, bone, segs=7, sway=0.0)

for side, n in ((1, "Left"), (-1, "Right")):
    sh = POS[n + "UpperArm"]
    el = POS[n + "LowerArm"]
    wr = POS[n + "Hand"]
    blob(sh, (0.034, 0.04, 0.034), WOOD, n + "UpperArm", segs=14)
    branch(sh, el, 0.033, 0.026, WOOD, n + "UpperArm", segs=14, knots=((0.3, 0.004, 0.3),), sway=0.004)
    blob(el, (0.027, 0.03, 0.027), WOOD, n + "LowerArm", segs=14)
    branch(el, wr, 0.027, 0.02, WOOD, n + "LowerArm", segs=14, knots=((0.25, 0.005, 0.3),), sway=0.004)
    hand(side, n, wr)
    # legs: long and thin, a round knee, a slight calf, thin ankle
    hip = POS[n + "UpperLeg"]
    kn = (0.09 * side, 0.56, 0.008)
    an = (0.09 * side, 0.1, -0.008)
    branch((hip[0], hip[1] + 0.05, hip[2]), kn, 0.046, 0.035, WOOD, n + "UpperLeg", segs=14, knots=((0.3, 0.005, 0.35),), sway=0.0)
    blob(kn, (0.036, 0.04, 0.038), WOOD, n + "LowerLeg", segs=14)
    blob((kn[0], kn[1] - 0.005, kn[2] + 0.02), (0.022, 0.024, 0.02), WOOD, n + "LowerLeg", segs=16)
    branch(kn, an, 0.034, 0.024, WOOD, n + "LowerLeg", segs=14, knots=((0.25, 0.008, 0.3),), sway=0.0)
    # bare rounded wooden foot with a flat sole and two toe grooves
    foot = (an[0] + 0.004 * side, 0.03, 0.04)
    blob(foot, (0.05, 0.045, 0.105), WOOD, n + "LowerLeg", segs=22, rings=12, phi0=0.0, phi1=math.pi * 0.5)
    blob((foot[0], 0.03, foot[2]), (0.05, 0.006, 0.105), WOOD, n + "LowerLeg", segs=22)
    blob((an[0], 0.06, -0.01), (0.03, 0.03, 0.04), WOOD, n + "LowerLeg", segs=14)
    for g in (-0.014, 0.014):
        blob((foot[0] + g, 0.05, foot[2] + 0.085), (0.002, 0.012, 0.012), CARVE, n + "LowerLeg", segs=8, rings=6)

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
    mat("iris", [0.3, 0.17, 0.08, 1]),
    mat("pupil", [0.01, 0.01, 0.01, 1]),
    mat("mouth", [0.16, 0.08, 0.05, 1]),
    mat("bat", [0.78, 0.62, 0.46, 1], 0),
    mat("shine", [1, 1, 1, 1]),
    mat("bark", [1, 1, 1, 1], 2),
    mat("shoe", [0.95, 0.95, 0.93, 1]),
    mat("grip", [1, 1, 1, 1], 3),
    mat("carved", [0.55, 0.3, 0.2, 1], 0),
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
