"""Paints the skins of the bot figures (assets/hook/textures/bots) and a contact sheet for looking at them: python bot_skins.py [sheet.png]"""
import random, sys, os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'assets', 'hook', 'textures', 'bots')


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def lit(c, k):
    return tuple(max(0, min(255, round(v * k))) for v in c)


# name: plate, dark joints, trim, glow, face, chest
BOTS = {
    'crystal': ('5a4a78', '1d1728', 'c9b8f0', 'ff5ad8', 'vee', 'core'),
    'sword': ('4c6a94', '151c2a', 'd6e2f2', '5fe0ff', 'slit', 'cross'),
    'mace': ('55565e', '17171b', 'd9a441', 'ff9a3d', 'two', 'plates'),
    'cart': ('b23a30', '221716', 'ece4d6', 'ffd75a', 'goggles', 'tnt'),
    'miner': ('7a6a55', '1f1b17', 'c9b48c', '58e6c8', 'lamp', 'straps'),
    'builder': ('e08a2c', '26221d', 'f4d14a', '8fe3ff', 'helmet', 'vest'),
    'villager': ('7b5a42', '241b16', 'c2a27c', '4fe07a', 'two', 'gem'),
    'auction': ('2f3340', '14151b', 'e8c35a', 'ffd970', 'cyclops', 'tie'),
    'spawner': ('3a4a5c', '11161d', '7f95ad', 'ff7a45', 'grille', 'cage'),
    'tpa': ('1f5a55', '0f1b1c', '58b8a2', 'c77dff', 'slit', 'core'),
    'elytra': ('8a78a8', '221c2e', 'e6dcaa', 'e28cff', 'vee', 'wings'),
    'pilot': ('6d4a30', '20160f', 'ece5d8', '7fd0ff', 'goggles', 'scarf'),
    'radar': ('55683e', '191d13', 'aebf86', '8dff6a', 'cyclops', 'radar'),
    'anchor': ('3c2a5c', '130e1e', '8a5cd8', 'ffb03a', 'grille', 'charge'),
}

FACES = {'head': (0, 0, 8, 8, 8), 'hat': (32, 0, 8, 8, 8), 'body': (16, 16, 8, 12, 4), 'jacket': (16, 32, 8, 12, 4),
         'rarm': (40, 16, 4, 12, 4), 'rsleeve': (40, 32, 4, 12, 4), 'larm': (32, 48, 4, 12, 4), 'lsleeve': (48, 48, 4, 12, 4),
         'rleg': (0, 16, 4, 12, 4), 'rpants': (0, 32, 4, 12, 4), 'lleg': (16, 48, 4, 12, 4), 'lpants': (0, 48, 4, 12, 4)}


class Skin:
    def __init__(self, name):
        self.im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
        self.d = random.Random(name)
        p, k, t, g, self.face, self.chest = BOTS[name]
        self.plate, self.dark, self.trim, self.glow = map(rgb, (p, k, t, g))

    def side(self, part, face):
        u, v, w, h, z = FACES[part]
        return {'top': (u + z, v, w, z), 'bottom': (u + z + w, v, w, z), 'right': (u, v + z, z, h), 'front': (u + z, v + z, w, h),
                'left': (u + z + w, v + z, z, h), 'back': (u + z * 2 + w, v + z, w, h)}[face]

    def px(self, part, face, x, y, c, a=255):
        u, v, w, h = self.side(part, face)
        if 0 <= x < w and 0 <= y < h:
            self.im.putpixel((u + x, v + y), tuple(c) + (a,))

    def rect(self, part, face, x, y, w, h, c, noise=0.05, slope=0.0):
        for j in range(h):
            for i in range(w):
                k = 1 + self.d.uniform(-noise, noise) - slope * (j / max(1, h - 1) - 0.35)
                self.px(part, face, x + i, y + j, lit(c, k))

    def around(self, part, y, h, c, noise=0.05, slope=0.0):
        for f in ('right', 'front', 'left', 'back'):
            self.rect(part, f, 0, y, self.side(part, f)[2], h, lit(c, {'front': 1.0, 'back': 0.88}.get(f, 0.93)), noise, slope)

    def plated(self, part, c):
        """A plate on every side: light upper edge, dark lower edge and corners."""
        for f in ('top', 'bottom', 'right', 'front', 'left', 'back'):
            _, _, w, h = self.side(part, f)
            b = {'top': 1.12, 'bottom': 0.6, 'front': 1.0, 'back': 0.88}.get(f, 0.93)
            self.rect(part, f, 0, 0, w, h, lit(c, b), 0.045, 0.22 if h > 4 else 0)
            for i in range(w):
                self.px(part, f, i, 0, lit(c, b * 1.22))
                self.px(part, f, i, h - 1, lit(c, b * 0.68))

    def light(self, part, face, x, y, k=1.0):
        self.px(part, face, x, y, mix(self.glow, (255, 255, 255), 0.35 * k))

    def halo(self, part, face, cells):
        for x, y in cells:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if (x + dx, y + dy) not in cells:
                    self.px(part, face, x + dx, y + dy, mix(self.dark, self.glow, 0.42))
        for x, y in cells:
            self.light(part, face, x, y)

    def paint(self):
        P, K, T, G = self.plate, self.dark, self.trim, self.glow
        # ---- head
        self.plated('head', P)
        self.rect('head', 'bottom', 0, 0, 8, 8, K)
        for f in ('right', 'left'):
            self.rect('head', f, 2, 3, 4, 3, lit(K, 1.3))
            self.rect('head', f, 3, 4, 2, 1, T)
            self.rect('head', f, 0, 7, 8, 1, K)
        for i in range(2, 6):
            for j in range(1, 7, 2):
                self.px('head', 'back', i, j, K)
        for j in range(8):
            for i in (3, 4):
                self.px('head', 'top', i, j, lit(T, 0.9 + 0.05 * (j % 2)))
        self.rect('head', 'front', 1, 6, 6, 2, lit(P, 0.72))
        for i in (2, 3, 4, 5):
            self.px('head', 'front', i, 7, K if i % 2 else lit(K, 1.6))
        F = self.face
        if F == 'slit':
            self.rect('head', 'front', 0, 3, 8, 3, K)
            self.halo('head', 'front', [(1, 4), (2, 4), (5, 4), (6, 4)])
            self.rect('hat', 'front', 3, 0, 2, 7, T, 0.04, 0.2)
            self.rect('hat', 'top', 3, 0, 2, 8, T)
            self.rect('hat', 'back', 3, 0, 2, 5, lit(T, 0.85))
        elif F == 'vee':
            self.rect('head', 'front', 0, 2, 8, 4, K)
            self.halo('head', 'front', [(1, 3), (2, 4), (5, 4), (6, 3)])
            for i, h in enumerate((4, 3, 1, 0, 0, 1, 3, 4)):
                self.rect('hat', 'front', i, 0, 1, max(1, h - 1), T if i in (0, 7) else lit(P, 1.15))
            for f in ('right', 'left'):
                self.rect('hat', f, 0, 0, 8, 2, lit(P, 1.1))
                self.rect('hat', f, 2 if f == 'right' else 3, 2, 3, 2, T)
        elif F == 'two':
            self.rect('head', 'front', 1, 2, 6, 4, K)
            self.halo('head', 'front', [(2, 3), (2, 4), (5, 3), (5, 4)])
            self.rect('head', 'front', 3, 2, 2, 5, lit(P, 1.1))
            self.around('hat', 0, 2, lit(P, 1.12))
            self.rect('hat', 'front', 0, 1, 8, 1, T)
        elif F in ('goggles',):
            self.rect('head', 'front', 0, 2, 8, 4, lit(T, 0.72))
            for x in (1, 5):
                self.rect('head', 'front', x, 3, 2, 2, G)
                self.light('head', 'front', x, 3, 2.2)
            self.around('hat', 2, 1, lit(K, 1.5))
            for x in (0, 4):
                for i, j in ((0, 2), (1, 2), (2, 2), (3, 2), (0, 5), (1, 5), (2, 5), (3, 5), (0, 3), (0, 4), (3, 3), (3, 4)):
                    self.px('hat', 'front', x + i, j, lit(T, 1.0 if j == 2 else 0.75))
        elif F == 'lamp':
            self.rect('head', 'front', 1, 3, 6, 3, K)
            self.halo('head', 'front', [(2, 4), (5, 4)])
            self.around('hat', 0, 2, lit(T, 0.85))
            self.rect('hat', 'top', 0, 0, 8, 8, T)
            self.rect('hat', 'front', 3, 0, 2, 2, (255, 244, 190), 0.0)
        elif F == 'helmet':
            self.rect('head', 'front', 0, 3, 8, 3, K)
            self.halo('head', 'front', [(1, 4), (2, 4), (3, 4), (4, 4), (5, 4), (6, 4)])
            self.rect('hat', 'top', 0, 0, 8, 8, T)
            self.rect('hat', 'top', 3, 0, 2, 8, lit(T, 1.15))
            self.around('hat', 0, 2, T)
            self.around('hat', 2, 1, lit(T, 0.78))
        elif F == 'cyclops':
            self.rect('head', 'front', 1, 1, 6, 6, K)
            self.halo('head', 'front', [(3, 3), (4, 3), (3, 4), (4, 4)])
            for i, j in ((2, 2), (5, 2), (2, 5), (5, 5)):
                self.px('head', 'front', i, j, lit(T, 0.8))
            self.rect('hat', 'right', 3, 1, 2, 4, T)
            self.rect('hat', 'left', 3, 1, 2, 4, T)
        elif F == 'grille':
            self.rect('head', 'front', 0, 2, 8, 6, K)
            self.halo('head', 'front', [(1, 3), (2, 3), (5, 3), (6, 3)])
            for i in range(0, 8, 2):
                self.rect('hat', 'front', i, 5, 1, 3, T, 0.04, 0.3)
            self.around('hat', 0, 1, lit(T, 0.9))
        # ---- body
        self.plated('body', lit(K, 1.35))
        self.rect('body', 'front', 0, 0, 8, 6, P, 0.045, 0.25)
        self.rect('body', 'back', 0, 0, 8, 6, lit(P, 0.88), 0.045, 0.25)
        for f in ('right', 'left'):
            self.rect('body', f, 0, 1, 4, 4, lit(P, 0.9))
        for i in range(8):
            self.px('body', 'front', i, 0, lit(P, 1.25))
            self.px('body', 'front', i, 5, lit(P, 0.62))
        for j in range(6, 9):
            self.rect('body', 'front', 2, j, 4, 1, lit(P, 0.95 - 0.1 * (j - 6)))
        self.around('body', 9, 1, lit(T, 0.85))
        self.rect('body', 'front', 3, 9, 2, 1, mix(G, (255, 255, 255), 0.2), 0)
        self.around('body', 10, 2, lit(P, 0.8), 0.045, 0.25)
        for j in range(1, 8):
            self.rect('body', 'back', 3, j, 2, 1, T if j % 2 else K)
        C = self.chest
        B = lambda x, y, w, h, c, n=0.04, part='body': self.rect(part, 'front', x, y, w, h, c, n)
        if C == 'core':
            B(2, 1, 4, 4, K)
            self.halo('body', 'front', [(3, 2), (4, 2), (3, 3), (4, 3)])
        elif C == 'cross':
            B(3, 0, 2, 6, T)
            B(1, 2, 6, 1, T)
            self.light('body', 'front', 3, 2); self.light('body', 'front', 4, 2)
        elif C == 'plates':
            for x, w in ((0, 3), (5, 3)):
                B(x, 1, w, 4, lit(P, 1.15), part='jacket')
                B(x, 4, w, 1, T, part='jacket')
            B(3, 1, 2, 4, K); self.light('body', 'front', 3, 3); self.light('body', 'front', 4, 3)
        elif C == 'tnt':
            for f in ('front', 'back'):
                self.rect('body', f, 0, 2, 8, 3, T)
                for x, col in ((0, (1, 1, 1)), (1, (0, 1, 0)), (2, (0, 1, 0)), ):
                    pass
            for x, y in ((0, 2), (1, 2), (1, 3), (1, 4), (3, 2), (3, 3), (3, 4), (4, 3), (5, 2), (5, 3), (5, 4), (6, 2), (7, 2), (7, 3), (7, 4)):
                self.px('body', 'front', x, y, K)
        elif C == 'straps':
            for x in (1, 6):
                B(x, 0, 1, 9, T)
            B(3, 2, 2, 2, K); self.light('body', 'front', 3, 2); self.light('body', 'front', 4, 3)
        elif C == 'vest':
            for f in ('front', 'back'):
                for x in (1, 6):
                    self.rect('body', f, x, 0, 1, 9, T)
                self.rect('body', f, 0, 4, 8, 1, (238, 240, 236))
        elif C == 'gem':
            B(0, 0, 8, 9, lit(P, 0.9)); B(3, 0, 2, 9, lit(T, 0.8))
            self.halo('body', 'front', [(3, 3), (4, 3), (3, 4), (4, 4)])
        elif C == 'tie':
            B(2, 0, 4, 6, (232, 232, 228)); B(3, 0, 2, 7, T); B(3, 1, 2, 1, lit(T, 0.7))
            for i in range(3):
                self.px('body', 'front', 1 - (i > 1), i, lit(P, 1.5)); self.px('body', 'front', 6 + (i > 1), i, lit(P, 1.5))
        elif C == 'cage':
            B(1, 1, 6, 7, lit(K, 0.8), 0.1)
            self.halo('body', 'front', [(3, 4), (4, 4), (3, 5), (4, 5)])
            for x in (0, 2, 5, 7):
                B(x, 0, 1, 9, lit(T, 0.75), part='jacket')
            B(0, 0, 8, 1, T, part='jacket'); B(0, 8, 8, 1, lit(T, 0.8), part='jacket')
        elif C == 'wings':
            for i in range(3):
                B(i, 1 + i, 1, 2, T); B(7 - i, 1 + i, 1, 2, T)
            self.halo('body', 'front', [(3, 3), (4, 3)])
            for i in range(4):
                self.rect('jacket', 'back', i, i, 1, 10 - i, lit(T, 0.95 - 0.06 * i)); self.rect('jacket', 'back', 7 - i, i, 1, 10 - i, lit(T, 0.95 - 0.06 * i))
        elif C == 'scarf':
            self.around('jacket', 0, 2, T); B(5, 2, 2, 5, lit(T, 0.92), part='jacket'); B(5, 6, 2, 1, (200, 60, 50), part='jacket')
            B(3, 2, 1, 7, lit(T, 0.7))
        elif C == 'radar':
            B(1, 0, 6, 6, K)
            for x, y in ((2, 0), (3, 0), (4, 0), (5, 0), (1, 1), (6, 1), (1, 2), (6, 2), (1, 3), (6, 3), (1, 4), (6, 4), (2, 5), (3, 5), (4, 5), (5, 5)):
                self.px('body', 'front', x, y, T)
            self.halo('body', 'front', [(3, 3), (4, 2), (5, 1)])
        elif C == 'charge':
            B(1, 1, 6, 4, K)
            for i, x in enumerate((1, 3, 5)):
                self.rect('body', 'front', x, 2, 2 if x < 5 else 2, 2, lit(G, 1.05 - 0.25 * i))
            for x, y in ((0, 6), (2, 8), (6, 7), (7, 3), (5, 10)):
                self.px('body', 'front', x, y, T)
        # ---- arms and legs
        for arm, sl in (('rarm', 'rsleeve'), ('larm', 'lsleeve')):
            self.plated(arm, lit(K, 1.35))
            self.around(arm, 0, 4, P, 0.045, 0.2)
            self.rect(arm, 'top', 0, 0, 4, 4, lit(P, 1.12))
            self.around(arm, 4, 1, K)
            self.around(arm, 7, 4, lit(P, 0.92), 0.045, 0.25)
            self.around(arm, 7, 1, T)
            self.around(arm, 11, 1, lit(K, 1.7))
            self.rect(arm, 'bottom', 0, 0, 4, 4, lit(K, 1.5))
            self.around(sl, 0, 2, lit(P, 1.14)); self.around(sl, 2, 1, T)
            self.rect(sl, 'top', 0, 0, 4, 4, lit(P, 1.2))
            out = 'right' if arm == 'rarm' else 'left'
            self.px(arm, out, 1, 9, mix(G, (255, 255, 255), 0.2)); self.px(arm, out, 2, 9, mix(G, (255, 255, 255), 0.2))
        for leg, pa in (('rleg', 'rpants'), ('lleg', 'lpants')):
            self.plated(leg, lit(K, 1.3))
            self.around(leg, 0, 4, lit(P, 0.86), 0.045, 0.25)
            self.around(leg, 4, 1, K)
            self.rect(leg, 'front', 0, 5, 4, 2, T)
            self.px(leg, 'front', 1, 5, lit(T, 1.2)); self.px(leg, 'front', 2, 6, lit(T, 0.8))
            self.around(leg, 8, 4, P, 0.045, 0.3)
            self.around(leg, 8, 1, lit(P, 1.2)); self.around(leg, 11, 1, lit(K, 1.2))
            self.rect(leg, 'bottom', 0, 0, 4, 4, K)
            self.around(pa, 10, 2, lit(P, 0.8), 0.04, 0.2)
        return self.im


def view(im, face):
    """The figure from the front or the back, with the second layer on top."""
    v = Image.new('RGBA', (16, 32), (0, 0, 0, 0))
    s = Skin('sword')
    order = (('head', 'hat', 4, 0), ('body', 'jacket', 4, 8), ('rarm', 'rsleeve', 0, 8), ('larm', 'lsleeve', 12, 8), ('rleg', 'rpants', 4, 20), ('lleg', 'lpants', 8, 20))
    for a, b, x, y in order:
        if face == 'back':
            x = 16 - x - s.side(a, 'back')[2]
        for p in (a, b):
            u, w, h, k = s.side(p, face)
            c = im.crop((u, w, u + h, w + k)); v.alpha_composite(c, (x, y))
    return v


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    sheet = Image.new('RGBA', (7 * 200, 2 * 210), (24, 24, 28, 255))
    for i, n in enumerate(BOTS):
        im = Skin(n).paint()
        im.save(os.path.join(OUT, n + '.png'))
        for k, f in enumerate(('front', 'back')):
            sheet.alpha_composite(view(im, f).resize((96 - 16 * k, 192 - 32 * k), 0), (i % 7 * 200 + 8 + k * 104, i // 7 * 210 + 10 + 32 * k))
    if len(sys.argv) > 1:
        sheet.save(sys.argv[1])
