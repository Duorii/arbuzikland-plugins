"""Рисует ресурсы арбузной рыбалки: рыб, снасти, кнопки, фоны окон, шкалу подсечки, стили подсказок.

Запуск из ArbuzikLand_Fishing/:  python3 tools/gen_art.py [путь к client-mod/src/main/resources]
Результат: resourcepack/ (готовый ресурспак) и, если указан путь, копия файлов рыбалки в ресурсы мода
(только свои: font/fishing.json, */fishing/*, tooltip fishing*; чужое не трогается).
Нужен Pillow. Фоны окон рисуются в 2× (S), значки — 32×32.
"""
import json, math, os, shutil, sys
from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import fish_art  # noqa: E402

ROOT = "resourcepack"
A = f"{ROOT}/assets/arbuzik"
S = 2
W, H = 176, 126

PANEL = (30, 24, 41, 255)
BORDER = (63, 49, 79, 255)
SLOT = (18, 14, 25, 255)
SLOT_EDGE = (62, 47, 82, 255)
SLOT_LIGHT = (84, 64, 108, 255)
BAR = (37, 29, 50, 255)
BAR_EDGE = (74, 57, 96, 255)
MELON = (255, 90, 110, 255)
LAMP = (255, 196, 107, 255)
RIND = (95, 208, 138, 255)
COIN = (255, 211, 90, 255)
BAD = (255, 107, 107, 255)
CREAM = (255, 241, 226, 255)
PLUM = (170, 130, 255, 255)
SEA = (90, 180, 255, 255)
DEEP = (40, 70, 130, 255)
FOAM = (200, 235, 255, 255)

RARITY = {"common": (216, 208, 228, 255), "uncommon": (95, 208, 138, 255), "rare": (90, 180, 255, 255),
          "epic": (192, 140, 255, 255), "legendary": (255, 196, 107, 255)}


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


def alpha(c, a):
    return c[:3] + (round(255 * a),)


# ================================================================ фоны окон

def slot_xy(i):
    return 8 + (i % 9) * 18, 18 + (i // 9) * 18


class Canvas:
    def __init__(self):
        self.im = Image.new("RGBA", (W * S, H * S), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.im)

    def rr(self, x0, y0, x1, y1, r, fill=None, outline=None, width=1):
        self.d.rounded_rectangle([x0 * S, y0 * S, x1 * S - 1, y1 * S - 1], r * S, fill=fill, outline=outline, width=width)

    def blend(self, fn):
        layer = Image.new("RGBA", self.im.size, (0, 0, 0, 0))
        fn(ImageDraw.Draw(layer))
        self.im.alpha_composite(layer)

    def blend_rr(self, x0, y0, x1, y1, r, fill):
        self.blend(lambda d: d.rounded_rectangle([x0 * S, y0 * S, x1 * S - 1, y1 * S - 1], r * S, fill=fill))

    def hline_grad(self, x0, x1, y, c0, c1, thick=1):
        for x in range(x0 * S, x1 * S):
            t = (x - x0 * S) / max(1, (x1 - x0) * S - 1)
            for k in range(thick):
                self.im.putpixel((x, y * S + k), mix(c0, c1, t))

    def hole(self, x, y):
        for yy in range(y * S, (y + 16) * S):
            for xx in range(x * S, (x + 16) * S):
                self.im.putpixel((xx, yy), (0, 0, 0, 0))

    def slot(self, i, edge=SLOT_EDGE, light=SLOT_LIGHT, fill=SLOT, big=False):
        x, y = slot_xy(i)
        if big:
            self.blend_rr(x - 5, y - 5, x + 21, y + 21, 7, alpha(edge, 0.18))
            self.rr(x - 3, y - 3, x + 19, y + 19, 5, fill=mix(fill, edge, 0.10), outline=edge)
        self.rr(x - 1, y - 1, x + 17, y + 17, 3, fill=fill, outline=edge)
        self.d.line([(x + 1) * S, (y - 1) * S + 1, (x + 15) * S, (y - 1) * S + 1], fill=alpha(light, 0.55))
        self.hole(x, y)

    def pad(self, i, color, big=False):
        x, y = slot_xy(i)
        self.blend_rr(x - 2, y - 2, x + 18, y + 18, 5, alpha(color, 0.16))
        self.slot(i, edge=mix(color, SLOT_EDGE, 0.35), light=color, fill=mix(SLOT, color, 0.07), big=big)

    def track(self, i0, i1, color=BAR_EDGE, fill=BAR):
        x0, y0 = slot_xy(i0)
        x1, y1 = slot_xy(i1)
        self.rr(x0 - 3, y0 - 3, x1 + 19, y1 + 19, 6, fill=fill, outline=color)

    def waves(self, y, x0=6, x1=W - 6, color=SEA, amp=1.2, period=14, a=0.35):
        def f(d):
            pts = []
            for x in range(x0 * S, x1 * S):
                xx = x / S
                pts.append((x, (y + math.sin(xx / period * 2 * math.pi) * amp) * S))
            d.line(pts, fill=alpha(color, a), width=S)
        self.blend(f)

    def bubbles(self, pts):
        for (x, y, r) in pts:
            self.blend(lambda d, x=x, y=y, r=r: d.ellipse([(x - r) * S, (y - r) * S, (x + r) * S, (y + r) * S],
                                                         outline=alpha(FOAM, 0.35), width=1))

    def save(self, name):
        half = W * S // 2
        os.makedirs(f"{A}/textures/font/fishing", exist_ok=True)
        for k, (a, b) in enumerate(((0, half), (half, W * S))):
            self.im.crop((a, 0, b, H * S)).save(f"{A}/textures/font/fishing/{name}_{'lr'[k]}.png")
        self.im.save(f"/tmp/fishing_bg_{name}.png")


def header_fish(c, x, y):
    """Маленькая рыбка 11×7 в шапке окна (вместо дольки арбуза у аукциона)."""
    rows = [
        "....MMM....",
        "..MMMMMM.T.",
        ".MkMMMMMMTT",
        "MMMMMMMMMT.",
        ".WWWWWWWWTT",
        "..WWWWWW.T.",
        "....WWW....",
    ]
    pal = {"M": MELON, "W": CREAM, "T": RIND, "k": (40, 16, 30, 255)}
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch in pal:
                c.d.rectangle([(x + i) * S, (y + j) * S, (x + i) * S + S - 1, (y + j) * S + S - 1], fill=pal[ch])


def panel():
    c = Canvas()
    c.rr(0, 0, W, H + 12, 7, fill=PANEL, outline=BORDER)
    # морская полоска сверху: от арбуза к воде
    c.hline_grad(12, W - 12, 0, MELON, SEA, thick=2)
    header_fish(c, 5, 4)
    for x in range(8 * S, (W - 8) * S):
        t = abs((x / S) - 88) / 80
        c.im.putpixel((x, 15 * S + 1), alpha(mix((70, 90, 130), PANEL, t), 1))
    return c


def bar_row(c, colors):
    c.rr(4, 106, W - 4, 126, 6, fill=BAR, outline=BAR_EDGE)
    for i, col in colors.items():
        c.pad(i, col)


def bg_main():
    c = panel()
    c.waves(81, amp=1.4, a=0.30)
    c.waves(85, amp=1.0, period=19, a=0.18)
    c.bubbles([(20, 78, 1.5), (160, 76, 1.2), (150, 81, 0.8), (60, 84, 0.8)])
    # поплавок посередине воды
    cx = 88
    c.d.line([cx * S, 50 * S, cx * S, 76 * S], fill=alpha(FOAM, 0.5), width=1)
    c.rr(cx - 2, 76, cx + 3, 81, 2, fill=MELON)
    c.rr(cx - 2, 79, cx + 3, 84, 2, fill=CREAM)
    c.pad(4, LAMP, big=True)
    for i, col in ((19, SEA), (21, RIND), (23, COIN), (25, PLUM)):
        c.pad(i, col, big=True)
    for i, col in ((37, RIND), (39, LAMP), (41, MELON), (43, SEA)):
        c.pad(i, col, big=True)
    bar_row(c, {49: BAD})
    c.save("main")


def bg_rod():
    c = panel()
    # леска: от удочки вверх и над гнёздами, с отводами к каждому гнезду
    rx, ry = slot_xy(19)
    pts = []
    for k in range(40):
        t = k / 39
        x = rx + 14 + (slot_xy(24)[0] + 8 - rx - 14) * t
        y = ry - 4 - math.sin(t * math.pi) * 0 - (1 - (2 * t - 1) ** 2) * 2 - 5 * (1 - t) ** 3
        pts.append((x * S, y * S))
    c.blend(lambda d: d.line(pts, fill=alpha(FOAM, 0.55), width=1))
    for i in (21, 22, 23, 24):
        x, y = slot_xy(i)
        c.blend(lambda d, x=x, y=y: d.line([(x + 8) * S, (y - 7) * S, (x + 8) * S, (y - 4) * S], fill=alpha(FOAM, 0.55), width=1))
    c.pad(19, LAMP, big=True)
    for i, col in ((21, MELON), (22, FOAM), (23, COIN), (24, RIND)):
        c.pad(i, col)
    c.pad(25, SEA)
    c.waves(63, amp=1.2, a=0.22)
    c.track(37, 43, color=mix(PLUM, BAR_EDGE, 0.4))
    for i in range(37, 44):
        c.pad(i, PLUM)
    bar_row(c, {45: CREAM, 49: SEA, 53: RIND})
    c.save("rod")


def bg_grid():
    c = panel()
    for i in range(45):
        c.slot(i)
    bar_row(c, {45: CREAM, 46: SLOT_EDGE, 49: COIN, 52: COIN, 53: RIND})
    c.save("grid")


def bg_skills():
    c = panel()
    c.pad(4, LAMP, big=True)
    c.waves(40, amp=1.0, a=0.18)
    c.track(20, 24, color=mix(RIND, BAR_EDGE, 0.5))
    for i, col in zip(range(20, 25), (RIND, SEA, MELON, LAMP, COIN)):
        c.pad(i, col)
    c.waves(72, amp=1.3, a=0.25)
    c.waves(76, amp=0.9, period=17, a=0.15)
    c.bubbles([(30, 82, 1.4), (140, 86, 1.0)])
    bar_row(c, {45: CREAM, 49: BAD})
    c.save("skills")


def bg_collection():
    c = panel()
    for r in range(5):
        c.pad(r * 9, SEA)
        for k in range(1, 9):
            c.slot(r * 9 + k)
    bar_row(c, {45: CREAM, 49: RIND, 53: CREAM})
    c.save("collection")


# ================================================================ шкала подсечки

BAR_W, BAR_H = 162, 13
TRACK_X, TRACK_W = 4, 154


def fight_glyphs():
    d = f"{A}/textures/font/fishing"
    os.makedirs(d, exist_ok=True)
    im = Image.new("RGBA", (BAR_W, BAR_H), (0, 0, 0, 0))
    g = ImageDraw.Draw(im)
    g.rounded_rectangle([0, 0, BAR_W - 1, BAR_H - 1], 4, fill=(22, 18, 32, 235), outline=(90, 70, 120, 255))
    # вода внутри дорожки
    for x in range(TRACK_X, TRACK_X + TRACK_W):
        t = (x - TRACK_X) / TRACK_W
        for y in range(3, BAR_H - 3):
            v = (y - 3) / (BAR_H - 6)
            col = mix((30, 60, 110, 255), (16, 30, 60, 255), v)
            if (y == 4 and (x // 3) % 4 == 0):
                col = mix(col, (120, 180, 255, 255), 0.35)
            im.putpixel((x, y), col)
    # метки
    for k in range(1, 10):
        x = TRACK_X + round(TRACK_W * k / 10)
        im.putpixel((x, BAR_H - 3), (90, 70, 120, 255))
    im.putpixel((BAR_W - 1, BAR_H // 2), (90, 70, 120, 255))
    im.save(f"{d}/bar.png")
    for name, col in (("zone", (60, 150, 95, 255)), ("zone_on", (110, 230, 150, 255))):
        z = Image.new("RGBA", (2, BAR_H), (0, 0, 0, 0))
        for y in range(2, BAR_H - 2):
            c = col if 3 <= y <= BAR_H - 4 else mix(col, (255, 255, 255, 255), 0.4)
            z.putpixel((0, y), c[:3] + (200,))
            z.putpixel((1, y), c[:3] + (200,))
        z.save(f"{d}/{name}.png")
    shape = [
        "...###...",
        ".#######.",
        "#k######.",
        "#########",
        "########.",
        ".#######.",
        "...###...",
    ]
    for r, (rname, col) in enumerate(RARITY.items()):
        m = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
        for j, row in enumerate(shape):
            for i, ch in enumerate(row):
                if ch == "#":
                    m.putpixel((i, j + 1), col if j < 4 else mix(col, (255, 255, 255, 255), 0.3))
                elif ch == "k":
                    m.putpixel((i, j + 1), (20, 14, 28, 255))
        # хвостик
        m.putpixel((8, 2), col)
        m.putpixel((8, 6), col)
        m.save(f"{d}/fish_{rname}.png")


# ================================================================ значки 32×32

N = 32
OUTLINE = (30, 16, 38, 255)


def shade(c, k):
    r, g, b = c[:3]
    if k > 0:
        return (int(r + (255 - r) * k), int(g + (255 - g) * k), int(b + (255 - b) * k), 255)
    k = -k
    return (int(r * (1 - k)), int(g * (1 - k)), int(b * (1 - k)), 255)


def finish(img):
    px = img.load()
    out = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    po = out.load()
    filled = lambda x, y: 0 <= x < N and 0 <= y < N and px[x, y][3] > 0
    same = lambda x, y, c: filled(x, y) and px[x, y][:3] == c[:3]
    for y in range(N):
        for x in range(N):
            if not filled(x, y):
                if any(filled(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    po[x, y] = OUTLINE
                continue
            c = px[x, y]
            if c[:3] == OUTLINE[:3] or c[3] == 254:
                po[x, y] = (c[0], c[1], c[2], 255)
                continue
            col = c
            if not same(x, y - 1, c) or not same(x - 1, y, c):
                col = shade(c, 0.35)
            elif not same(x, y + 1, c) or not same(x + 1, y, c):
                col = shade(c, -0.30)
            po[x, y] = col
    return out


FLAT = lambda c: (c[0], c[1], c[2], 254)
K = OUTLINE
WHITE = (250, 246, 240, 255)
GREEN = (80, 200, 110, 255)
DGREEN = (40, 140, 70, 255)
RED = (240, 70, 85, 255)
GOLD = (255, 196, 60, 255)
DGOLD = (200, 130, 30, 255)
BROWN = (150, 95, 50, 255)
DBROWN = (100, 60, 35, 255)
GRAY = (120, 110, 135, 255)
LGRAY = (175, 168, 190, 255)
BLUE = (90, 170, 255, 255)
DBLUE = (50, 100, 190, 255)
PINK = (255, 120, 160, 255)
PURPLE = (160, 120, 240, 255)
GLASS = (200, 230, 255, 255)
COPPER = (214, 120, 70, 255)
IRON = (210, 214, 222, 255)
DIAMOND = (110, 230, 220, 255)
GHOST = (92, 76, 116, 255)

UI, GEAR = {}, {}


def make(store, name, raw=False):
    def deco(fn):
        img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
        fn(ImageDraw.Draw(img), img)
        store[name] = img if raw else finish(img)
        return fn
    return deco


ui = lambda name, raw=False: make(UI, name, raw)
gear = lambda name, raw=False: make(GEAR, name, raw)


def arrow(d, color, left):
    pts = [(3, 16), (15, 4), (15, 11), (28, 11), (28, 21), (15, 21), (15, 28)]
    if not left:
        pts = [(31 - x, y) for x, y in pts]
    d.polygon(pts, fill=color)


def rod_shape(d, color=BROWN, line=GLASS):
    d.line([4, 28, 24, 5], fill=color, width=3)
    d.line([4, 28, 9, 22], fill=FLAT(DBROWN), width=3)
    d.ellipse([7, 21, 12, 26], fill=LGRAY)
    d.line([25, 4, 28, 18], fill=FLAT(line))
    d.rectangle([26, 18, 29, 22], fill=MELON)
    d.rectangle([26, 21, 29, 23], fill=WHITE)


def float_shape(d, top, bottom, stick=WHITE):
    d.line([15, 2, 15, 8], fill=FLAT(stick), width=2)
    d.ellipse([8, 7, 23, 22], fill=top)
    d.pieslice([8, 7, 23, 22], 0, 180, fill=bottom)
    d.line([15, 22, 15, 29], fill=FLAT(GRAY), width=2)


def coil(d, color, inner=None):
    d.ellipse([3, 6, 28, 26], fill=color)
    d.ellipse([10, 11, 21, 21], fill=inner or (0, 0, 0, 0))
    for k in range(4):
        d.arc([3 + k, 6 + k, 28 - k, 26 - k], 200, 330, fill=FLAT(shade(color, 0.3 if k % 2 else -0.15)))


def hook_shape(d, color):
    d.rectangle([18, 2, 21, 5], fill=color)
    d.line([19, 4, 19, 20], fill=color, width=3)
    d.arc([8, 13, 21, 28], 0, 180, fill=color, width=3)
    d.line([9, 20, 9, 14], fill=color, width=3)
    d.polygon([(6, 16), (9, 11), (12, 16)], fill=color)


def badge(d, color):
    d.rounded_rectangle([2, 2, 29, 29], 6, fill=color)


# ---- кнопки
@ui("back")
def _(d, img):
    d.arc([6, 6, 29, 27], 270, 90, fill=CREAM, width=4)
    d.rectangle([10, 6, 18, 9], fill=CREAM)
    d.rectangle([10, 24, 18, 27], fill=CREAM)
    d.polygon([(2, 7.5), (11, 0), (11, 15)], fill=CREAM)


@ui("close")
def _(d, img):
    badge(d, RED)
    d.line([9, 9, 22, 22], fill=FLAT(WHITE), width=4)
    d.line([22, 9, 9, 22], fill=FLAT(WHITE), width=4)


@ui("prev")
def _(d, img): arrow(d, RIND, True)


@ui("next")
def _(d, img): arrow(d, RIND, False)


@ui("prev_off")
def _(d, img): arrow(d, (70, 60, 84, 255), True)


@ui("next_off")
def _(d, img): arrow(d, (70, 60, 84, 255), False)


@ui("rod")
def _(d, img): rod_shape(d)


@ui("shop")
def _(d, img):
    # лавка: навес в арбузную полоску над прилавком
    d.rectangle([4, 14, 27, 28], fill=BROWN)
    d.rectangle([4, 14, 27, 16], fill=DBROWN)
    for k in range(6):
        d.polygon([(2 + k * 5, 6), (7 + k * 5, 6), (7 + k * 5, 12), (2 + k * 5, 12)], fill=MELON if k % 2 == 0 else WHITE)
    d.rectangle([2, 4, 29, 6], fill=DGREEN)
    d.rectangle([10, 19, 21, 25], fill=BLUE)
    d.point([(13, 21), (14, 21), (15, 22)], fill=FLAT(WHITE))


@ui("sell")
def _(d, img):
    d.ellipse([3, 9, 28, 28], fill=GOLD)
    d.ellipse([7, 13, 24, 24], fill=COIN)
    d.polygon([(11, 3), (20, 3), (24, 9), (7, 9)], fill=BLUE)
    d.rectangle([13, 15, 18, 22], fill=FLAT(DGOLD))


@ui("sell_all")
def _(d, img):
    for k, (x, y) in enumerate(((2, 14), (12, 10), (8, 3))):
        d.ellipse([x, y, x + 17, y + 17], fill=GOLD if k % 2 == 0 else COIN)
        d.ellipse([x + 5, y + 5, x + 12, y + 12], fill=FLAT(DGOLD))


@ui("skills")
def _(d, img):
    d.polygon([(16, 2), (20, 11), (30, 12), (22, 19), (25, 29), (16, 23), (7, 29), (10, 19), (2, 12), (12, 11)], fill=RIND)
    d.polygon([(16, 9), (18, 14), (23, 14), (19, 18), (20, 23), (16, 20), (12, 23), (13, 18), (9, 14), (14, 14)], fill=FLAT(shade(RIND, 0.4)))


@ui("collection")
def _(d, img):
    d.rounded_rectangle([3, 4, 28, 28], 3, fill=BLUE)
    d.rectangle([6, 7, 25, 25], fill=DBLUE)
    for k, col in enumerate((MELON, LAMP, RIND)):
        y = 9 + k * 6
        d.ellipse([9, y, 18, y + 4], fill=col)
        d.polygon([(18, y + 2), (22, y), (22, y + 4)], fill=col)


@ui("records")
def _(d, img):
    d.polygon([(7, 4), (24, 4), (23, 14), (16, 19), (8, 14)], fill=GOLD)
    d.arc([1, 4, 11, 14], 90, 270, fill=GOLD, width=2)
    d.arc([20, 4, 30, 14], 270, 90, fill=GOLD, width=2)
    d.rectangle([14, 18, 17, 23], fill=DGOLD)
    d.rectangle([9, 24, 22, 28], fill=BROWN)


@ui("tournament")
def _(d, img):
    d.polygon([(16, 3), (25, 10), (25, 22), (28, 25), (3, 25), (6, 22), (6, 10)], fill=GOLD)
    d.ellipse([13, 25, 18, 30], fill=DGOLD)
    d.line([16, 0, 16, 4], fill=FLAT(DGOLD), width=2)
    d.line([10, 12, 10, 21], fill=FLAT(shade(GOLD, 0.4)), width=2)


@ui("help")
def _(d, img):
    d.polygon([(2, 6), (15, 5), (15, 28), (2, 28)], fill=SEA)
    d.polygon([(16, 5), (29, 6), (29, 28), (16, 28)], fill=SEA)
    d.rectangle([4, 7, 14, 25], fill=WHITE)
    d.rectangle([17, 7, 27, 25], fill=WHITE)
    for y in (10, 14, 18, 22):
        d.line([6, y, 12, y], fill=FLAT(LGRAY))
        d.line([19, y, 25, y], fill=FLAT(LGRAY))


@ui("wallet")
def _(d, img):
    d.rounded_rectangle([2, 9, 27, 28], 3, fill=BROWN)
    d.rounded_rectangle([18, 15, 30, 23], 2, fill=DBROWN)
    d.ellipse([21, 17, 25, 21], fill=GOLD)
    d.ellipse([6, 1, 17, 12], fill=GOLD)
    d.rectangle([10, 4, 13, 9], fill=FLAT(DGOLD))


@ui("stats")
def _(d, img):
    d.rounded_rectangle([3, 3, 28, 28], 4, fill=(60, 48, 80, 255))
    for k, (h, col) in enumerate(((10, MELON), (16, LAMP), (21, RIND), (13, SEA))):
        d.rectangle([6 + k * 6, 26 - h, 9 + k * 6, 25], fill=col)


@ui("unknown")
def _(d, img):
    d.ellipse([3, 8, 24, 24], fill=GRAY)
    d.polygon([(23, 16), (30, 10), (30, 22)], fill=GRAY)
    q = [".##.", "#..#", "...#", "..#.", "..#.", "....", "..#."]
    for j, row in enumerate(q):
        for i, ch in enumerate(row):
            if ch == "#":
                d.point([(11 + i, 12 + j)], fill=FLAT(WHITE))


def ghost(draw_fn):
    def fn(d, img):
        draw_fn(d)
        px = img.load()
        for y in range(N):
            for x in range(N):
                if px[x, y][3] > 0:
                    px[x, y] = GHOST[:3] + (150,)
    return fn


@ui("empty_float", raw=True)
def _(d, img): ghost(lambda dd: float_shape(dd, GRAY, GRAY, GRAY))(d, img)


@ui("empty_line", raw=True)
def _(d, img): ghost(lambda dd: coil(dd, GRAY))(d, img)


@ui("empty_hook", raw=True)
def _(d, img): ghost(lambda dd: hook_shape(dd, GRAY))(d, img)


@ui("empty_bait", raw=True)
def _(d, img):
    def worm(dd):
        dd.line([(4, 20), (9, 14), (14, 20), (19, 14), (24, 20), (28, 16)], fill=GRAY, width=4, joint="curve")
    ghost(worm)(d, img)


@ui("empty_enchant", raw=True)
def _(d, img):
    def book(dd):
        dd.rounded_rectangle([5, 4, 26, 28], 2, fill=GRAY)
    ghost(book)(d, img)


def book_shape(d):
    d.rounded_rectangle([5, 4, 26, 28], 2, fill=PURPLE)
    d.rectangle([5, 4, 8, 28], fill=FLAT(shade(PURPLE, -0.35)))
    d.rectangle([24, 6, 26, 26], fill=WHITE)
    # рыбка на обложке
    d.ellipse([11, 12, 19, 18], fill=GOLD)
    d.polygon([(19, 15), (23, 12), (23, 18)], fill=GOLD)


@ui("enchant")
def _(d, img): book_shape(d)


@ui("reset")
def _(d, img):
    d.arc([4, 4, 27, 27], 30, 330, fill=MELON, width=4)
    d.polygon([(22, 1), (30, 8), (21, 11)], fill=MELON)


@ui("profile")
def _(d, img):
    d.ellipse([9, 3, 22, 16], fill=LAMP)
    d.rounded_rectangle([5, 17, 26, 29], 5, fill=SEA)


@ui("level")
def _(d, img):
    d.polygon([(16, 2), (29, 16), (16, 30), (3, 16)], fill=RIND)
    d.polygon([(16, 8), (23, 16), (16, 24), (9, 16)], fill=FLAT(shade(RIND, 0.45)))


@ui("trophy")
def _(d, img):
    d.polygon([(7, 4), (24, 4), (23, 14), (16, 19), (8, 14)], fill=GOLD)
    d.rectangle([14, 18, 17, 23], fill=DGOLD)
    d.rectangle([9, 24, 22, 28], fill=BROWN)
    d.ellipse([11, 7, 19, 12], fill=FLAT(MELON))


@ui("top_level")
def _(d, img):
    d.rectangle([3, 18, 10, 29], fill=LGRAY)
    d.rectangle([12, 9, 19, 29], fill=GOLD)
    d.rectangle([21, 14, 28, 29], fill=COPPER)
    d.polygon([(15.5, 1), (18, 6), (13, 6)], fill=GOLD)


@ui("top_caught")
def _(d, img):
    d.polygon([(4, 10), (27, 10), (24, 29), (7, 29)], fill=BLUE)
    d.rectangle([3, 8, 28, 11], fill=LGRAY)
    for k, col in enumerate((MELON, LAMP)):
        d.ellipse([7 + k * 8, 2 + k * 2, 16 + k * 8, 8 + k * 2], fill=col)


@ui("top_weight")
def _(d, img):
    d.polygon([(8, 10), (23, 10), (28, 29), (3, 29)], fill=GRAY)
    d.ellipse([12, 3, 19, 11], fill=(0, 0, 0, 0), outline=GRAY, width=2)
    d.rectangle([10, 17, 21, 22], fill=FLAT(LAMP))


@ui("top_wins")
def _(d, img):
    d.polygon([(16, 3), (25, 10), (25, 22), (28, 25), (3, 25), (6, 22), (6, 10)], fill=GOLD)
    d.ellipse([13, 25, 18, 30], fill=DGOLD)
    d.polygon([(16, 9), (18, 14), (23, 14), (19, 17), (20, 22), (16, 19), (12, 22), (13, 17), (9, 14), (14, 14)], fill=FLAT(WHITE))


@ui("skill_luck")
def _(d, img):
    for (x, y) in ((9, 8), (22, 8), (9, 21), (22, 21)):
        d.ellipse([x - 7, y - 7, x + 7, y + 7], fill=GREEN)
    d.line([16, 16, 24, 30], fill=DGREEN, width=3)


@ui("skill_patience")
def _(d, img):
    d.ellipse([3, 3, 28, 28], fill=LAMP)
    d.ellipse([7, 7, 24, 24], fill=WHITE)
    d.line([16, 16, 16, 9], fill=FLAT(K), width=2)
    d.line([16, 16, 21, 19], fill=FLAT(K), width=2)


@ui("skill_strength")
def _(d, img):
    d.rounded_rectangle([2, 12, 8, 20], 2, fill=GRAY)
    d.rounded_rectangle([23, 12, 29, 20], 2, fill=GRAY)
    d.rectangle([8, 14, 23, 17], fill=LGRAY)
    d.rounded_rectangle([5, 9, 10, 23], 2, fill=MELON)
    d.rounded_rectangle([21, 9, 26, 23], 2, fill=MELON)


@ui("skill_giant")
def _(d, img):
    d.ellipse([2, 6, 24, 26], fill=SEA)
    d.polygon([(23, 16), (30, 8), (30, 24)], fill=SEA)
    d.point([(8, 13), (9, 13)], fill=FLAT(K))
    d.polygon([(14, 2), (18, 6), (10, 6)], fill=LAMP)


@ui("skill_trader")
def _(d, img):
    d.ellipse([4, 4, 27, 27], fill=GOLD)
    d.ellipse([8, 8, 23, 23], fill=COIN)
    d.rectangle([14, 10, 17, 21], fill=FLAT(DGOLD))
    d.rectangle([11, 12, 20, 14], fill=FLAT(DGOLD))
    d.rectangle([11, 17, 20, 19], fill=FLAT(DGOLD))


WATER_ICONS = {
    "river": ((90, 170, 255, 255), "river"), "lake": ((110, 210, 190, 255), "lily"),
    "swamp": ((120, 140, 70, 255), "reed"), "ocean": ((70, 130, 230, 255), "wave"),
    "warm": ((255, 150, 100, 255), "coral"), "cold": ((180, 225, 255, 255), "ice"),
    "deep": ((60, 80, 170, 255), "deep"), "jungle": ((80, 200, 110, 255), "leaf"),
    "cave": ((150, 130, 210, 255), "crystal"), "cherry": ((255, 160, 200, 255), "petal"),
    "mushroom": ((200, 120, 140, 255), "mush"),
}


def water_icon(kind, col):
    def fn(d, img):
        d.rounded_rectangle([2, 2, 29, 29], 7, fill=mix(col, (20, 20, 40, 255), 0.55))
        d.rectangle([4, 18, 27, 27], fill=col)
        if kind == "river":
            d.line([(4, 12), (10, 9), (16, 12), (22, 9), (27, 12)], fill=FLAT(WHITE), width=2)
        elif kind == "lily":
            d.pieslice([8, 12, 24, 24], 30, 330, fill=GREEN)
            d.ellipse([14, 6, 19, 11], fill=PINK)
        elif kind == "reed":
            for x in (9, 15, 21):
                d.line([x, 6, x, 20], fill=GREEN, width=2)
                d.rectangle([x - 1, 5, x + 1, 10], fill=BROWN)
        elif kind == "wave":
            d.arc([5, 6, 20, 21], 180, 360, fill=FLAT(WHITE), width=3)
            d.arc([14, 8, 28, 22], 180, 300, fill=FLAT(WHITE), width=2)
        elif kind == "coral":
            d.line([16, 20, 16, 6], fill=MELON, width=3)
            d.line([16, 12, 10, 6], fill=MELON, width=3)
            d.line([16, 14, 22, 8], fill=MELON, width=3)
        elif kind == "ice":
            d.polygon([(8, 18), (12, 6), (17, 18)], fill=WHITE)
            d.polygon([(15, 18), (21, 9), (25, 18)], fill=GLASS)
        elif kind == "deep":
            d.ellipse([10, 6, 22, 14], fill=(30, 30, 60, 255))
            d.ellipse([20, 4, 24, 8], fill=LAMP)
        elif kind == "leaf":
            d.ellipse([6, 5, 25, 17], fill=GREEN)
            d.line([6, 11, 25, 11], fill=FLAT(DGREEN))
        elif kind == "crystal":
            d.polygon([(16, 3), (21, 10), (16, 20), (11, 10)], fill=PURPLE)
            d.polygon([(23, 9), (26, 14), (23, 20), (20, 14)], fill=PINK)
        elif kind == "petal":
            for (x, y) in ((16, 7), (10, 12), (22, 12)):
                d.ellipse([x - 4, y - 4, x + 4, y + 4], fill=PINK)
            d.ellipse([14, 10, 18, 14], fill=LAMP)
        elif kind == "mush":
            d.rectangle([14, 11, 18, 20], fill=WHITE)
            d.pieslice([7, 3, 25, 19], 180, 360, fill=RED)
            d.point([(12, 7), (19, 6), (16, 9)], fill=FLAT(WHITE))
    return fn


for wk, (wc, kind) in WATER_ICONS.items():
    make(UI, "water_" + wk)(water_icon(kind, wc))


# ---- снасти
@gear("float_cork")
def _(d, img): float_shape(d, MELON, (210, 170, 110, 255))


@gear("float_melon")
def _(d, img):
    float_shape(d, GREEN, MELON)
    d.point([(12, 17), (18, 17), (15, 19)], fill=FLAT(K))


@gear("float_glow")
def _(d, img):
    float_shape(d, (255, 240, 140, 255), (120, 220, 255, 255), stick=LAMP)
    d.point([(5, 6), (26, 9), (6, 20), (27, 22)], fill=FLAT((255, 250, 200, 255)))


@gear("line_thread")
def _(d, img): coil(d, (225, 215, 200, 255), BROWN)


@gear("line_silk")
def _(d, img): coil(d, (250, 250, 255, 255), LAMP)


@gear("line_spider")
def _(d, img):
    coil(d, (200, 200, 210, 255), (60, 50, 70, 255))
    d.line([15, 0, 15, 6], fill=FLAT(LGRAY))
    d.ellipse([12, 0, 18, 5], fill=(50, 40, 60, 255))


@gear("line_netherite")
def _(d, img): coil(d, (80, 70, 80, 255), (160, 90, 60, 255))


@gear("hook_copper")
def _(d, img): hook_shape(d, COPPER)


@gear("hook_iron")
def _(d, img): hook_shape(d, IRON)


@gear("hook_gold")
def _(d, img): hook_shape(d, GOLD)


@gear("hook_diamond")
def _(d, img): hook_shape(d, DIAMOND)


@gear("bait_worm")
def _(d, img):
    d.line([(4, 22), (9, 15), (14, 21), (19, 15), (24, 21), (28, 16)], fill=(220, 120, 130, 255), width=4, joint="curve")
    d.point([(28, 15)], fill=FLAT(K))


@gear("bait_bread")
def _(d, img):
    d.ellipse([4, 8, 28, 26], fill=(220, 170, 100, 255))
    d.ellipse([9, 12, 23, 22], fill=(250, 230, 190, 255))


@gear("bait_grasshopper")
def _(d, img):
    d.ellipse([6, 12, 24, 20], fill=GREEN)
    d.ellipse([20, 9, 28, 17], fill=GREEN)
    d.line([10, 18, 4, 27], fill=DGREEN, width=2)
    d.line([16, 14, 12, 4], fill=DGREEN, width=2)
    d.line([12, 4, 6, 10], fill=DGREEN, width=2)
    d.point([(25, 12)], fill=FLAT(K))


@gear("bait_firefly")
def _(d, img):
    d.ellipse([3, 3, 28, 28], fill=(255, 240, 140, 120))
    d.ellipse([10, 12, 21, 23], fill=(255, 230, 80, 255))
    d.ellipse([11, 6, 19, 13], fill=(60, 50, 70, 255))
    d.ellipse([5, 8, 13, 14], fill=GLASS)
    d.ellipse([18, 8, 26, 14], fill=GLASS)


@gear("bait_melon")
def _(d, img):
    d.pieslice([2, -8, 30, 24], 0, 180, fill=DGREEN)
    d.pieslice([4, -8, 28, 22], 0, 180, fill=WHITE)
    d.pieslice([5, -8, 27, 21], 0, 180, fill=MELON)
    d.rectangle([0, 0, 31, 7], fill=(0, 0, 0, 0))
    d.point([(11, 12), (16, 15), (21, 12)], fill=FLAT(K))


@gear("bait_shrimp")
def _(d, img):
    d.arc([5, 5, 27, 27], 160, 400, fill=PINK, width=6)
    d.point([(24, 12)], fill=FLAT(K))
    d.line([26, 10, 30, 4], fill=FLAT(PINK))


@gear("bait_magic")
def _(d, img):
    d.polygon([(16, 2), (25, 14), (16, 29), (7, 14)], fill=PURPLE)
    d.polygon([(16, 7), (21, 14), (16, 23), (11, 14)], fill=FLAT((220, 190, 255, 255)))
    d.point([(4, 5), (28, 8), (27, 25)], fill=FLAT(WHITE))


@gear("book")
def _(d, img): book_shape(d)


# ================================================================ подсказки, шрифт, модели

def tooltip(name, c0, c1):
    d = f"{A}/textures/gui/sprites/tooltip"
    os.makedirs(d, exist_ok=True)
    bg = Image.new("RGBA", (100, 100), (0, 0, 0, 0))
    for y in range(8, 92):
        t = (y - 8) / 83
        col = mix((22, 22, 40), (14, 14, 26), t)
        for x in range(8, 92):
            bg.putpixel((x, y), col[:3] + (242,))
    for (cx, cy) in ((8, 8), (91, 8), (8, 91), (91, 91)):
        bg.putpixel((cx, cy), (0, 0, 0, 0))
    bg.save(f"{d}/{name}_background.png")
    fr = Image.new("RGBA", (100, 100), (0, 0, 0, 0))
    for y in range(9, 91):
        col = mix(c0, c1, (y - 9) / 81)
        fr.putpixel((9, y), col[:3] + (220,))
        fr.putpixel((90, y), col[:3] + (220,))
    for x in range(10, 90):
        fr.putpixel((x, 9), c0[:3] + (235,))
        fr.putpixel((x, 90), c1[:3] + (170,))
    for (cx, cy) in ((9, 9), (90, 9), (9, 90), (90, 90)):
        fr.putpixel((cx, cy), (0, 0, 0, 0))
    fr.save(f"{d}/{name}_frame.png")
    json.dump({"gui": {"scaling": {"type": "nine_slice", "width": 100, "height": 100, "border": 9}}},
              open(f"{d}/{name}_background.png.mcmeta", "w"), indent=2)
    json.dump({"gui": {"scaling": {"type": "nine_slice", "width": 100, "height": 100, "border": 10, "stretch_inner": True}}},
              open(f"{d}/{name}_frame.png.mcmeta", "w"), indent=2)


def item(path, img):
    os.makedirs(os.path.dirname(f"{A}/textures/item/{path}.png"), exist_ok=True)
    os.makedirs(os.path.dirname(f"{A}/models/item/{path}.json"), exist_ok=True)
    os.makedirs(os.path.dirname(f"{A}/items/{path}.json"), exist_ok=True)
    img.save(f"{A}/textures/item/{path}.png")
    json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"arbuzik:item/{path}"}},
              open(f"{A}/models/item/{path}.json", "w"), indent=2)
    json.dump({"model": {"type": "minecraft:model", "model": f"arbuzik:item/{path}"}},
              open(f"{A}/items/{path}.json", "w"), indent=2)


FIGHT_ASCENT = int(os.environ.get("FIGHT_ASCENT", "10"))
BG_ASCENT = 13


def build_font():
    os.makedirs(f"{A}/font", exist_ok=True)
    adv = {}
    for bit in range(9):
        adv[chr(0xF001 + bit)] = -(1 << bit)
        adv[chr(0xF011 + bit)] = 1 << bit
    prov = [{"type": "space", "advances": adv}]
    prov.append({"type": "bitmap", "file": "arbuzik:font/fishing/bar.png", "height": BAR_H, "ascent": FIGHT_ASCENT, "chars": [""]})
    prov.append({"type": "bitmap", "file": "arbuzik:font/fishing/zone.png", "height": BAR_H, "ascent": FIGHT_ASCENT, "chars": [""]})
    prov.append({"type": "bitmap", "file": "arbuzik:font/fishing/zone_on.png", "height": BAR_H, "ascent": FIGHT_ASCENT, "chars": [""]})
    for k, r in enumerate(RARITY):
        prov.append({"type": "bitmap", "file": f"arbuzik:font/fishing/fish_{r}.png", "height": 9,
                     "ascent": FIGHT_ASCENT - 2, "chars": [chr(0xE010 + k)]})
    for k, name in enumerate(("main", "rod", "grid", "skills", "collection")):
        for j, side in enumerate("lr"):
            prov.append({"type": "bitmap", "file": f"arbuzik:font/fishing/{name}_{side}.png", "height": H,
                         "ascent": BG_ASCENT, "chars": [chr(0xE020 + k * 2 + j)]})
    with open(f"{A}/font/fishing.json", "w", encoding="utf-8") as f:
        json.dump({"providers": prov}, f, indent=2, ensure_ascii=True)


def build_items():
    for name, f in fish_art.FISH.items():
        im = fish_art.draw(f, name)
        item(f"fishing/fish/{name}", im)
        item(f"fishing/fish/{name}_unknown", fish_art.silhouette(im))
    for name, im in GEAR.items():
        item(f"fishing/gear/{name}", im)
    for name, im in UI.items():
        item(f"fishing/ui/{name}", im)
    allimgs = list(GEAR.items()) + list(UI.items())
    sheet = Image.new("RGBA", (12 * 72, ((len(allimgs) + 11) // 12) * 72), (30, 24, 41, 255))
    for k, (n, im) in enumerate(allimgs):
        sheet.alpha_composite(im.resize((64, 64), Image.NEAREST), ((k % 12) * 72 + 4, (k // 12) * 72 + 4))
    sheet.save("/tmp/fishing_icons.png")


def build_pack():
    with open(f"{ROOT}/pack.mcmeta", "w", encoding="utf-8") as f:
        json.dump({"pack": {"description": "Arbuzik Land — рыбалка", "pack_format": 75,
                            "min_format": 75, "max_format": 75}}, f, indent=2, ensure_ascii=False)
    fish_art.draw(fish_art.FISH["melon_carp"], "melon_carp").resize((128, 128), Image.NEAREST).save(f"{ROOT}/pack.png")


OWN = ["font/fishing.json", "textures/font/fishing", "textures/item/fishing", "models/item/fishing", "items/fishing"]

if __name__ == "__main__":
    if os.path.isdir(ROOT):
        shutil.rmtree(ROOT)
    os.makedirs(A, exist_ok=True)
    bg_main(); bg_rod(); bg_grid(); bg_skills(); bg_collection()
    fight_glyphs(); build_font(); build_items()
    tooltip("fishing", SEA, (70, 90, 160, 255))
    for r, col in RARITY.items():
        tooltip("fishing_" + r, col, mix(col, (40, 30, 60, 255), 0.55))
    build_pack()
    if len(sys.argv) > 1:
        dst = os.path.join(sys.argv[1], "assets/arbuzik")
        for rel in OWN:
            p = os.path.join(dst, rel)
            if os.path.isdir(p):
                shutil.rmtree(p)
            elif os.path.isfile(p):
                os.remove(p)
            src = os.path.join(A, rel)
            os.makedirs(os.path.dirname(p), exist_ok=True)
            (shutil.copytree if os.path.isdir(src) else shutil.copy)(src, p)
        tdst = os.path.join(dst, "textures/gui/sprites/tooltip")
        os.makedirs(tdst, exist_ok=True)
        tsrc = os.path.join(A, "textures/gui/sprites/tooltip")
        for fn in os.listdir(tsrc):
            shutil.copy(os.path.join(tsrc, fn), os.path.join(tdst, fn))
        print("скопировано в", dst)
    print(len(fish_art.FISH), "рыб,", len(GEAR), "снастей,", len(UI), "кнопок")
