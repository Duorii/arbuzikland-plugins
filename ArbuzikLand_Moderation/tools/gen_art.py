"""Рисует ресурсы модерации: фоны окон (как «буквы» шрифта), кнопки 32×32, стиль подсказок.
Основа — генератор биржи и аукциона (тот же стиль), но свои фоны, значки и шрифт arbuzik:moderation.

Запуск из ArbuzikLand_Moderation/:  python3 tools/gen_art.py [путь к client-mod/src/main/resources]
Результат: resourcepack/ (готовый ресурспак) и, если указан путь, копия СВОИХ файлов (moderation*)
в ресурсы мода — чужие файлы мода не трогаются.
Нужен Pillow. Все размеры ниже — в пикселях интерфейса Minecraft (GUI), фоны рисуются в 2× (S).
"""
import json, math, os, shutil, sys
from PIL import Image, ImageDraw

ROOT = "resourcepack"
A = f"{ROOT}/assets/arbuzik"
S = 2                     # во сколько раз фон детальнее пикселя интерфейса
W, H = 176, 126           # фон закрывает окно сундука 9×6 от верха до конца 6-го ряда
HOLES = os.environ.get("HOLES", "1") == "1"   # прозрачные ячейки (предметы видны под рисунком)

PANEL = (30, 24, 41, 255)       # цвет окна мода (HandledScreenMixin.PANEL)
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


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


def alpha(c, a):
    return c[:3] + (round(255 * a),)


# ---------------------------------------------------------------- фоны окон

def slot_xy(i):
    return 8 + (i % 9) * 18, 18 + (i // 9) * 18


class Canvas:
    def __init__(self):
        self.im = Image.new("RGBA", (W * S, H * S), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.im)

    def rr(self, x0, y0, x1, y1, r, fill=None, outline=None, width=1):
        self.d.rounded_rectangle([x0 * S, y0 * S, x1 * S - 1, y1 * S - 1], r * S, fill=fill, outline=outline, width=width)

    def blend_rr(self, x0, y0, x1, y1, r, fill):
        layer = Image.new("RGBA", self.im.size, (0, 0, 0, 0))
        ImageDraw.Draw(layer).rounded_rectangle([x0 * S, y0 * S, x1 * S - 1, y1 * S - 1], r * S, fill=fill)
        self.im.alpha_composite(layer)

    def hline_grad(self, x0, x1, y, c0, c1, thick=1):
        for x in range(x0 * S, x1 * S):
            t = (x - x0 * S) / max(1, (x1 - x0) * S - 1)
            for k in range(thick):
                self.im.putpixel((x, y * S + k), mix(c0, c1, t))

    def glow(self, cx, cy, rx, ry, color, strength):
        px = self.im.load()
        for y in range(int((cy - ry) * S), int((cy + ry) * S)):
            for x in range(int((cx - rx) * S), int((cx + rx) * S)):
                if not (0 <= x < W * S and 0 <= y < H * S):
                    continue
                dx = (x / S - cx) / rx
                dy = (y / S - cy) / ry
                d = dx * dx + dy * dy
                if d >= 1 or px[x, y][3] == 0:
                    continue
                k = (1 - d) ** 2 * strength
                r, g, b, a = px[x, y]
                px[x, y] = (round(r + (color[0] - r) * k), round(g + (color[1] - g) * k), round(b + (color[2] - b) * k), a)

    def hole(self, x, y):
        """Ячейка 16×16 под предмет: прозрачная, чтобы предмет не закрывался рисунком."""
        if HOLES:
            for yy in range(y * S, (y + 16) * S):
                for xx in range(x * S, (x + 16) * S):
                    self.im.putpixel((xx, yy), (0, 0, 0, 0))

    def slot(self, i, edge=SLOT_EDGE, light=SLOT_LIGHT, fill=SLOT, big=False):
        x, y = slot_xy(i)
        if big:
            self.blend_rr(x - 5, y - 5, x + 21, y + 21, 7, alpha(edge, 0.18))
            self.rr(x - 3, y - 3, x + 19, y + 19, 5, fill=mix(fill, edge, 0.10), outline=edge)
        self.rr(x - 1, y - 1, x + 17, y + 17, 3, fill=fill, outline=edge)
        # блик сверху: тонкая светлая полоска
        self.d.line([(x + 1) * S, (y - 1) * S + 1, (x + 15) * S, (y - 1) * S + 1], fill=alpha(light, 0.55))
        self.hole(x, y)

    def pad(self, i, color):
        """Кнопка: ячейка с цветной кромкой и мягким свечением."""
        x, y = slot_xy(i)
        self.blend_rr(x - 2, y - 2, x + 18, y + 18, 5, alpha(color, 0.16))
        self.slot(i, edge=mix(color, SLOT_EDGE, 0.35), light=color, fill=mix(SLOT, color, 0.07))

    def track(self, i0, i1, color):
        """Полоса-подложка под рядом кнопок."""
        x0, y0 = slot_xy(i0)
        x1, _ = slot_xy(i1)
        self.rr(x0 - 3, y0 - 3, x1 + 19, y0 + 19, 6, fill=BAR, outline=alpha(color, 1) if False else BAR_EDGE)

    def save(self, name):
        # левая и правая половины — отдельные «буквы» (в атласе шрифта картинка не больше 256 px)
        half = W * S // 2
        for k, (a, b) in enumerate(((0, half), (half, W * S))):
            part = self.im.crop((a, 0, b, H * S))
            part.save(f"{A}/textures/font/moderation/{name}_{'lr'[k]}.png")
        self.im.save(f"/tmp/moderation_bg_{name}.png")


def panel():
    c = Canvas()
    # окно: те же скругление, цвет и кромка, что у мода; низ продолжается окном мода
    c.rr(0, 0, W, H + 12, 7, fill=PANEL, outline=BORDER)
    c.glow(88, 0, 120, 34, (255, 236, 220), 0.05)
    # арбузная полоска сверху (как у всех окон мода)
    c.hline_grad(12, W - 12, 0, MELON, LAMP, thick=2)
    c.glow(88, 1, 70, 6, MELON, 0.12)
    # шапка: долька арбуза перед заголовком
    melon_icon(c, 6, 5)
    # разделитель под шапкой
    for x in range(8 * S, (W - 8) * S):
        t = abs((x / S) - 88) / 80
        c.im.putpixel((x, 15 * S + 1), alpha(mix((90, 70, 115), PANEL, t), 1))
    return c


def melon_icon(c, x, y):
    """Маленькая пиксельная долька арбуза 10×8 в шапке."""
    rows = [
        "GGGGGGGGGGGG",
        "gggggggggggg",
        "gWWWWWWWWWWg",
        ".WRRRRRRRRW.",
        "..RRkRRkRR..",
        "...RRRRRR...",
        "....RkRR....",
        ".....RR.....",
    ]
    pal = {"G": (40, 140, 70, 255), "g": RIND, "W": (250, 236, 220, 255), "R": MELON, "k": (40, 16, 30, 255)}
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch in pal:
                c.d.rectangle([(x + i) * S, (y + j) * S, (x + i) * S + S - 1, (y + j) * S + S - 1], fill=pal[ch])


RULE_SLOTS = [10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25,
              28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43]


def arrow_between(c, i0, i1, color):
    """Маленькая стрелка «шаг → шаг» между двумя ячейками одного ряда."""
    x0, y0 = slot_xy(i0)
    x1, _ = slot_xy(i1)
    mx = (x0 + 18 + x1) // 2
    cy = y0 + 8
    for k in range(3):
        c.d.line([(mx - 3 + k) * S, (cy - 3 + k) * S, (mx - 3 + k) * S, (cy + 3 - k) * S + S - 1], fill=color, width=S)


def bg_rules():
    c = panel()
    # мягкая подложка под пунктами правил
    c.blend_rr(4, 30, W - 4, 104, 6, alpha(BAR, 0.55))
    for i in RULE_SLOTS:
        c.slot(i)
    c.rr(4, 104, W - 4, 126, 6, fill=BAR, outline=BAR_EDGE)
    for i, col in {45: BAD, 47: LAMP, 51: PLUM, 53: COIN}.items():
        c.pad(i, col)
    c.slot(49, edge=MELON, light=CREAM, fill=mix(SLOT, MELON, 0.06), big=True)
    c.save("rules")


def bg_term():
    c = panel()
    c.slot(11, edge=LAMP, light=CREAM, fill=mix(SLOT, LAMP, 0.05))
    c.slot(13, edge=MELON, light=CREAM, fill=mix(SLOT, MELON, 0.06), big=True)
    c.pad(15, PLUM)
    # лестница сроков: дорожка без ячеек — кнопки-сроки сами по себе «таблетки»
    x0, y0 = slot_xy(28)
    x1, _ = slot_xy(34)
    c.rr(x0 - 4, y0 - 4, x1 + 20, y0 + 20, 8, fill=BAR, outline=BAR_EDGE)
    c.hline_grad(x0 + 2, x1 + 14, y0 + 19, RIND, BAD, thick=1)
    for i in range(28, 35):
        # пустые «гнёзда» лестницы: занятые закроются кнопками-сроками
        c.slot(i, edge=BAR_EDGE, light=BAR_EDGE, fill=mix(BAR, SLOT, 0.5))
    c.pad(40, CREAM)
    c.pad(45, LAMP)
    c.slot(49, edge=RIND, light=CREAM, fill=mix(SLOT, RIND, 0.08), big=True)
    c.pad(53, BAD)
    c.save("term")


def bg_check():
    c = panel()
    # красноватая «тревожная» подсветка сверху
    c.glow(88, 20, 90, 30, MELON, 0.10)
    c.pad(4, LAMP)
    c.slot(13, edge=MELON, light=CREAM, fill=mix(SLOT, MELON, 0.07))
    c.track(20, 24, RIND)
    c.pad(20, LAMP)
    c.slot(22, edge=RIND, light=CREAM, fill=mix(SLOT, RIND, 0.08), big=True)
    c.pad(24, CREAM)
    arrow_between(c, 20, 22, alpha(CREAM, 0.8))
    arrow_between(c, 22, 24, alpha(CREAM, 0.8))
    c.pad(38, PLUM)
    c.pad(42, BAD)
    c.rr(4, 104, W - 4, 126, 6, fill=BAR, outline=BAR_EDGE)
    c.pad(49, RIND)
    c.save("check")


# ---------------------------------------------------------------- кнопки 32×32

N = 32
OUTLINE = (30, 16, 38, 255)


def shade(c, k):
    r, g, b = c[:3]
    if k > 0:
        return (int(r + (255 - r) * k), int(g + (255 - g) * k), int(b + (255 - b) * k), 255)
    k = -k
    return (int(r * (1 - k)), int(g * (1 - k)), int(b * (1 - k)), 255)


def finish(img):
    """Объём как у иконок Esc-меню: блик сверху-слева, тень снизу-справа, тёмный контур."""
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
PINK = (255, 120, 160, 255)
PURPLE = (160, 120, 240, 255)
GLASS = (200, 230, 255, 255)

ICONS = {}


def icon(name):
    def deco(fn):
        img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
        fn(ImageDraw.Draw(img), img)
        ICONS[name] = finish(img)
        return fn
    return deco


def arrow(d, color, left):
    pts = [(3, 16), (15, 4), (15, 11), (28, 11), (28, 21), (15, 21), (15, 28)]
    if not left:
        pts = [(31 - x, y) for x, y in pts]
    d.polygon(pts, fill=color)


# пиксельные цифры 3×5 для кнопок «+N»
DIGITS = {
    "0": ["###", "#.#", "#.#", "#.#", "###"], "1": ["##", ".#", ".#", ".#", ".#"],
    "2": ["###", "..#", "###", "#..", "###"], "3": ["###", "..#", "###", "..#", "###"],
    "4": ["#.#", "#.#", "###", "..#", "..#"], "5": ["###", "#..", "###", "..#", "###"],
    "6": ["###", "#..", "###", "#.#", "###"], "7": ["###", "..#", "..#", "..#", "..#"],
    "8": ["###", "#.#", "###", "#.#", "###"], "9": ["###", "#.#", "###", "..#", "###"],
    "K": ["#.#", "#.#", "##.", "#.#", "#.#"], "+": ["...", ".#.", "###", ".#.", "..."],
    "-": ["...", "...", "###", "...", "..."],
}


def text_px(img, s, color, y, scale=2):
    widths = [len(DIGITS[ch][0]) * scale for ch in s]
    total = sum(widths) + (len(s) - 1) * scale // 2 * 2 // 2
    gap = 1 if total > 26 else 2
    total = sum(widths) + (len(s) - 1) * gap
    x = (N - total) // 2
    for ch, w in zip(s, widths):
        for j, row in enumerate(DIGITS[ch]):
            for i, v in enumerate(row):
                if v == "#":
                    for a in range(scale):
                        for b in range(scale):
                            img.putpixel((x + i * scale + a, y + j * scale + b), color)
        x += w + gap



def badge(d, color, box=(2, 2, 29, 29), r=6):
    d.rounded_rectangle(list(box), r, fill=color)


DARKRED = (170, 40, 60, 255)
ORANGE = (255, 140, 60, 255)
TAN = (214, 170, 110, 255)
SKIN = (240, 196, 150, 255)
DARK = (60, 48, 72, 255)
POISON = (120, 220, 90, 255)


# ---------------------------------------------------------------- общие кнопки

@icon("close")
def _(d, img):
    badge(d, RED)
    d.line([9, 9, 22, 22], fill=FLAT(WHITE), width=4)
    d.line([22, 9, 9, 22], fill=FLAT(WHITE), width=4)


@icon("back")
def _(d, img):
    d.arc([6, 6, 29, 27], 270, 90, fill=CREAM, width=4)
    d.rectangle([10, 6, 18, 9], fill=CREAM)
    d.rectangle([10, 24, 18, 27], fill=CREAM)
    d.polygon([(2, 7.5), (11, 0), (11, 15)], fill=CREAM)


@icon("confirm")
def _(d, img):
    # молоток судьи на зелёной плашке
    badge(d, GREEN)
    d.polygon([(8, 9), (15, 2), (21, 8), (14, 15)], fill=FLAT(WHITE))
    d.line([15, 12, 25, 22], fill=FLAT(WHITE), width=3)
    d.rectangle([6, 23, 18, 26], fill=FLAT(WHITE))


@icon("confirm_off")
def _(d, img):
    badge(d, GRAY)
    d.polygon([(8, 9), (15, 2), (21, 8), (14, 15)], fill=FLAT(LGRAY))
    d.line([15, 12, 25, 22], fill=FLAT(LGRAY), width=3)
    d.rectangle([6, 23, 18, 26], fill=FLAT(LGRAY))


@icon("history")
def _(d, img):
    d.polygon([(3, 5), (15, 4), (15, 28), (3, 28)], fill=PURPLE)
    d.polygon([(16, 4), (28, 5), (28, 28), (16, 28)], fill=PURPLE)
    d.rectangle([5, 7, 14, 25], fill=WHITE)
    d.rectangle([17, 7, 26, 25], fill=WHITE)
    for y in (10, 14, 18):
        d.line([7, y, 12, y], fill=FLAT(LGRAY))
    d.ellipse([15, 14, 30, 29], fill=LAMP)
    d.ellipse([17, 16, 28, 27], fill=CREAM)
    d.line([22, 18, 22, 22, 25, 22], fill=FLAT(K), width=1)


def boot(d, color, sole):
    d.polygon([(9, 3), (18, 3), (18, 17), (28, 21), (28, 27), (6, 27), (6, 20), (9, 17)], fill=color)
    d.rectangle([6, 25, 28, 28], fill=sole)


@icon("kick")
def _(d, img):
    boot(d, BROWN, DBROWN)
    for y in (8, 12, 16):
        d.line([2, y, 5, y], fill=FLAT(CREAM))


@icon("kick_off")
def _(d, img):
    boot(d, GRAY, (90, 82, 104, 255))


@icon("switch_mute")
def _(d, img):
    d.rounded_rectangle([2, 4, 26, 21], 5, fill=CREAM)
    d.polygon([(7, 20), (13, 20), (6, 27)], fill=CREAM)
    for x in (9, 14, 19):
        d.rectangle([x, 11, x + 2, 13], fill=FLAT(GRAY))
    d.line([4, 27, 28, 3], fill=FLAT(RED), width=3)


@icon("switch_ban")
def _(d, img):
    d.polygon([(4, 11), (13, 2), (21, 10), (12, 19)], fill=LGRAY)
    d.line([16, 15, 28, 27], fill=BROWN, width=4)
    d.rectangle([2, 25, 16, 28], fill=DBROWN)


@icon("empty")
def _(d, img):
    d.pieslice([1, -10, 30, 25], 0, 180, fill=DGREEN)
    d.pieslice([2, -10, 29, 23], 0, 180, fill=GREEN)
    d.pieslice([4, -10, 27, 21], 0, 180, fill=WHITE)
    d.pieslice([5, -10, 26, 20], 0, 180, fill=MELON)
    d.rectangle([0, 0, 31, 5], fill=(0, 0, 0, 0))
    d.line([9, 10, 12, 10], fill=FLAT(K))
    d.line([18, 10, 21, 10], fill=FLAT(K))
    d.point([(15, 14), (16, 14)], fill=FLAT(K))


def paper(d):
    d.polygon([(5, 3), (21, 3), (27, 9), (27, 29), (5, 29)], fill=WHITE)
    d.polygon([(21, 3), (27, 9), (21, 9)], fill=LGRAY)
    for y in (13, 17, 21):
        d.line([9, y, 20, y], fill=FLAT(LGRAY))


@icon("note")
def _(d, img):
    paper(d)
    d.line([14, 27, 29, 12], fill=LAMP, width=4)
    d.polygon([(11, 30), (12, 25), (16, 29)], fill=TAN)


@icon("note_done")
def _(d, img):
    paper(d)
    d.ellipse([15, 15, 31, 31], fill=GREEN)
    d.line([18, 23, 21, 26, 27, 19], fill=FLAT(WHITE), width=2)


@icon("first_time")
def _(d, img):
    # росток: «впервые»
    d.rectangle([14, 14, 17, 29], fill=DGREEN)
    d.ellipse([3, 6, 16, 17], fill=GREEN)
    d.ellipse([15, 2, 29, 14], fill=GREEN)
    d.line([6, 15, 14, 9], fill=FLAT(DGREEN))
    d.line([25, 6, 17, 11], fill=FLAT(DGREEN))


@icon("repeat")
def _(d, img):
    d.arc([4, 4, 27, 27], 200, 340, fill=ORANGE, width=4)
    d.arc([4, 4, 27, 27], 20, 160, fill=ORANGE, width=4)
    d.polygon([(22, 3), (30, 10), (21, 13)], fill=ORANGE)
    d.polygon([(9, 28), (1, 21), (10, 18)], fill=ORANGE)


@icon("term_lock")
def _(d, img):
    d.rounded_rectangle([2, 4, 29, 27], 6, fill=GRAY)
    d.arc([10, 6, 21, 19], 180, 360, fill=FLAT(LGRAY), width=2)
    d.rectangle([10, 12, 21, 12], fill=FLAT(LGRAY))
    d.rounded_rectangle([8, 13, 23, 24], 2, fill=FLAT(LGRAY))
    d.rectangle([15, 16, 16, 20], fill=FLAT(GRAY))


# ---------------------------------------------------------------- пункты правил

@icon("rule_cheat")
def _(d, img):
    # «рентген»-глаз с помехами
    d.ellipse([2, 8, 29, 24], fill=WHITE)
    d.ellipse([10, 9, 21, 23], fill=RED)
    d.ellipse([13, 12, 18, 20], fill=FLAT(K))
    d.point([(14, 13)], fill=FLAT(WHITE))
    for x, y, w in ((1, 4, 9), (20, 27, 10), (24, 4, 6)):
        d.rectangle([x, y, x + w, y + 1], fill=FLAT(GREEN))


@icon("rule_bug")
def _(d, img):
    for y in (12, 17, 22):
        d.line([4, y - 2, 27, y + 2], fill=FLAT(K))
        d.line([4, y + 2, 27, y - 2], fill=FLAT(K))
    d.ellipse([8, 9, 23, 29], fill=DGREEN)
    d.line([15, 10, 15, 28], fill=FLAT(K))
    d.ellipse([10, 3, 21, 12], fill=DARK)
    d.line([12, 4, 8, 0], fill=FLAT(K))
    d.line([19, 4, 23, 0], fill=FLAT(K))
    d.point([(12, 7), (19, 7)], fill=FLAT(RED))


@icon("rule_grief")
def _(d, img):
    d.rectangle([4, 9, 27, 29], fill=RED)
    d.rectangle([4, 15, 27, 22], fill=WHITE)
    for x in (7, 12, 17, 22):
        d.rectangle([x, 17, x + 2, 20], fill=FLAT(K))
    d.line([16, 8, 18, 3, 22, 2], fill=FLAT(LGRAY), width=2)
    d.ellipse([21, 0, 26, 5], fill=LAMP)


@icon("rule_theft")
def _(d, img):
    d.rectangle([3, 13, 28, 29], fill=BROWN)
    d.rectangle([3, 13, 28, 15], fill=DBROWN)
    d.polygon([(3, 12), (8, 3), (28, 3), (28, 12)], fill=BROWN)
    d.rectangle([13, 15, 18, 20], fill=GOLD)
    d.line([20, 30, 30, 8], fill=FLAT(LGRAY), width=3)
    d.line([30, 8, 26, 6], fill=FLAT(LGRAY), width=2)


@icon("rule_refuse")
def _(d, img):
    # дверь и стрелка «вышел»
    d.rectangle([3, 3, 17, 29], fill=BROWN)
    d.rectangle([5, 5, 15, 27], fill=DBROWN)
    d.point([(13, 16)], fill=FLAT(GOLD))
    d.polygon([(16, 13), (24, 13), (24, 8), (31, 16), (24, 24), (24, 19), (16, 19)], fill=RED)


@icon("rule_multi")
def _(d, img):
    for ox, col, a in ((12, LGRAY, 1), (2, SKIN, 1)):
        d.rectangle([ox + 4, 3, ox + 13, 12], fill=col)
        d.rectangle([ox + 2, 14, ox + 15, 28], fill=BLUE if ox == 2 else GRAY)
    d.point([(8, 7), (11, 7)], fill=FLAT(K))


@icon("rule_scam")
def _(d, img):
    d.ellipse([3, 3, 28, 28], fill=GOLD)
    d.ellipse([7, 7, 24, 24], fill=COIN)
    d.line([14, 2, 17, 10, 13, 17, 18, 29], fill=FLAT(K), width=2)
    d.line([20, 20, 29, 29], fill=FLAT(RED), width=3)
    d.line([29, 20, 20, 29], fill=FLAT(RED), width=3)


@icon("rule_nick")
def _(d, img):
    d.polygon([(9, 6), (29, 6), (29, 22), (9, 22), (3, 14)], fill=TAN)
    d.ellipse([6, 12, 9, 15], fill=FLAT(DBROWN))
    for y in (11, 16):
        d.line([13, y, 25, y], fill=FLAT(DBROWN))
    d.line([7, 13, 2, 27], fill=FLAT(LGRAY))


@icon("rule_staff")
def _(d, img):
    d.polygon([(3, 24), (3, 8), (10, 15), (16, 5), (22, 15), (29, 8), (29, 24)], fill=GOLD)
    d.rectangle([3, 24, 29, 28], fill=DGOLD)
    for x in (9, 16, 23):
        d.ellipse([x - 2, 18, x + 1, 21], fill=FLAT(RED))
    d.line([16, 6, 14, 14, 18, 20, 15, 28], fill=FLAT(K), width=1)


def bubble(d, box, color):
    x0, y0, x1, y1 = box
    d.rounded_rectangle([x0, y0, x1, y1], 4, fill=color)
    d.polygon([(x0 + 4, y1 - 1), (x0 + 10, y1 - 1), (x0 + 3, y1 + 6)], fill=color)


@icon("rule_insult")
def _(d, img):
    bubble(d, (2, 3, 29, 21), RED)
    d.text((5, 7), "#@!", fill=FLAT(WHITE))


@icon("rule_family")
def _(d, img):
    d.ellipse([2, 4, 17, 19], fill=PINK)
    d.ellipse([14, 4, 29, 19], fill=PINK)
    d.polygon([(3, 14), (28, 14), (15.5, 28)], fill=PINK)
    d.line([16, 6, 13, 13, 18, 18, 15, 26], fill=FLAT(K), width=2)


@icon("rule_spam")
def _(d, img):
    bubble(d, (12, 1, 30, 11), LGRAY)
    bubble(d, (7, 9, 25, 19), CREAM)
    bubble(d, (2, 17, 20, 26), LAMP)
    for x in (6, 10, 14):
        d.point([(x, 21)], fill=FLAT(K))


@icon("rule_ads")
def _(d, img):
    d.polygon([(4, 12), (11, 12), (25, 4), (25, 27), (11, 19), (4, 19)], fill=RED)
    d.rectangle([4, 12, 11, 19], fill=CREAM)
    d.rectangle([7, 19, 11, 27], fill=LGRAY)
    for y, x in ((8, 28), (15, 29), (22, 28)):
        d.line([27, y, x + 2, y + (0 if y == 15 else (-2 if y < 15 else 2))], fill=FLAT(LAMP))


@icon("rule_toxic")
def _(d, img):
    d.rectangle([12, 2, 19, 9], fill=GLASS)
    d.ellipse([4, 8, 27, 30], fill=GLASS)
    d.ellipse([6, 14, 25, 29], fill=POISON)
    d.ellipse([12, 17, 19, 23], fill=FLAT(WHITE))
    d.point([(14, 19), (17, 19)], fill=FLAT(K))
    d.rectangle([11, 1, 20, 3], fill=BROWN)


@icon("rule_politics")
def _(d, img):
    d.polygon([(16, 2), (30, 28), (2, 28)], fill=LAMP)
    d.rectangle([15, 10, 17, 20], fill=FLAT(K))
    d.rectangle([15, 23, 17, 25], fill=FLAT(K))


@icon("rule_fake")
def _(d, img):
    paper(d)
    d.arc([10, 9, 21, 19], 200, 30, fill=FLAT(RED), width=2)
    d.line([18, 18, 16, 21, 16, 23], fill=FLAT(RED), width=2)
    d.rectangle([15, 25, 17, 27], fill=FLAT(RED))


@icon("rule_other")
def _(d, img):
    d.polygon([(4, 3), (26, 3), (26, 29), (4, 29)], fill=DARKRED)
    d.rectangle([7, 3, 9, 29], fill=FLAT(shade(DARKRED, -0.3)))
    d.rectangle([12, 8, 23, 12], fill=GOLD)


# ---------------------------------------------------------------- окно проверки

@icon("check_card")
def _(d, img):
    d.ellipse([2, 2, 22, 22], fill=LGRAY)
    d.ellipse([5, 5, 19, 19], fill=GLASS)
    d.arc([7, 7, 15, 15], 180, 270, fill=FLAT(WHITE), width=2)
    d.line([19, 19, 29, 29], fill=BROWN, width=5)


@icon("step_download")
def _(d, img):
    d.rectangle([12, 2, 19, 15], fill=LAMP)
    d.polygon([(6, 14), (25, 14), (15.5, 24)], fill=LAMP)
    d.rectangle([3, 22, 6, 29], fill=LGRAY)
    d.rectangle([25, 22, 28, 29], fill=LGRAY)
    d.rectangle([3, 26, 28, 29], fill=LGRAY)


def monitor(d):
    d.rounded_rectangle([2, 3, 29, 22], 2, fill=DARK)
    d.rectangle([4, 5, 27, 20], fill=(40, 90, 160, 255))
    d.rectangle([13, 22, 18, 26], fill=GRAY)
    d.rectangle([8, 26, 23, 28], fill=GRAY)


@icon("step_code")
def _(d, img):
    monitor(d)
    for x in (7, 12, 17, 22):
        d.rectangle([x, 11, x + 2, 13], fill=FLAT(WHITE))


@icon("step_code_done")
def _(d, img):
    monitor(d)
    for x in (6, 10, 14):
        d.rectangle([x, 11, x + 2, 13], fill=FLAT(WHITE))
    d.ellipse([16, 12, 31, 27], fill=GREEN)
    d.line([19, 19, 22, 22, 28, 16], fill=FLAT(WHITE), width=2)


@icon("step_accept")
def _(d, img):
    d.rounded_rectangle([2, 6, 25, 20], 5, fill=GREEN)
    d.line([7, 13, 11, 16, 18, 9], fill=FLAT(WHITE), width=2)
    d.polygon([(19, 15), (19, 30), (23, 26), (26, 31), (28, 30), (25, 25), (30, 25)], fill=WHITE)


@icon("chat")
def _(d, img):
    bubble(d, (2, 4, 29, 21), CREAM)
    for x in (9, 15, 21):
        d.rectangle([x, 11, x + 2, 13], fill=FLAT(GRAY))


@icon("chat_new")
def _(d, img):
    bubble(d, (2, 6, 27, 22), CREAM)
    for x in (8, 13, 18):
        d.rectangle([x, 13, x + 2, 15], fill=FLAT(GRAY))
    d.ellipse([21, 0, 31, 10], fill=RED)


@icon("confess")
def _(d, img):
    d.rectangle([5, 2, 7, 30], fill=BROWN)
    d.polygon([(8, 3), (28, 3), (24, 9), (28, 15), (8, 15)], fill=WHITE)


@icon("status_ok")
def _(d, img):
    badge(d, GREEN, r=13)
    d.line([8, 16, 13, 21, 24, 10], fill=FLAT(WHITE), width=3)


@icon("status_wait")
def _(d, img):
    d.rectangle([7, 2, 24, 4], fill=BROWN)
    d.rectangle([7, 27, 24, 29], fill=BROWN)
    d.polygon([(9, 5), (22, 5), (16.5, 16), (22, 26), (9, 26), (14.5, 16)], fill=GLASS)
    d.polygon([(11, 7), (20, 7), (16, 13)], fill=LAMP)
    d.polygon([(16, 20), (21, 25), (10, 25)], fill=LAMP)


def clock(d, face, hand):
    d.ellipse([2, 2, 29, 29], fill=face)
    d.ellipse([5, 5, 26, 26], fill=CREAM)
    for a in range(0, 360, 90):
        x = 15.5 + 9 * math.cos(math.radians(a))
        y = 15.5 + 9 * math.sin(math.radians(a))
        d.point([(round(x), round(y))], fill=FLAT(GRAY))
    d.line([15, 15, 15, 8], fill=FLAT(hand), width=2)
    d.line([15, 15, 21, 18], fill=FLAT(hand), width=2)


@icon("timer")
def _(d, img): clock(d, LAMP, K)


@icon("timer_red")
def _(d, img): clock(d, RED, RED)


@icon("timer_pause")
def _(d, img):
    clock(d, GREEN, GRAY)
    d.rectangle([19, 17, 22, 29], fill=FLAT(DGREEN))
    d.rectangle([25, 17, 28, 29], fill=FLAT(DGREEN))


# ---------------------------------------------------------------- кнопки сроков

GLYPHS = dict(DIGITS)
GLYPHS.update({
    "М": ["#...#", "##.##", "#.#.#", "#...#", "#...#"],
    "Ч": ["#..#", "#..#", "#..#", ".###", "...#"],
    "Д": [".###.", ".#.#.", ".#.#.", "#####", "#...#"],
    "∞": [".##.##.", "#..#..#", "#..#..#", ".##.##.", "......."],
})


def label_px(img, s, color, y, scale=2):
    widths = [len(GLYPHS[ch][0]) * scale for ch in s]
    gap = 1 if sum(widths) + (len(s) - 1) * 2 > 26 else 2
    total = sum(widths) + (len(s) - 1) * gap
    x = (N - total) // 2
    for ch, w in zip(s, widths):
        for j, row in enumerate(GLYPHS[ch]):
            for i, v in enumerate(row):
                if v == "#":
                    for a in range(scale):
                        for b in range(scale):
                            img.putpixel((x + i * scale + a, y + j * scale + b), color)
        x += w + gap


TERMS = ["15m", "30m", "1h", "2h", "3h", "6h", "12h", "1d", "2d", "3d", "5d", "7d", "14d", "30d", "60d", "90d", "perm"]


def term_label(code):
    if code == "perm":
        return "∞"
    n, u = code[:-1], code[-1]
    return n + {"m": "М", "h": "Ч", "d": "Д"}[u]


def term_color(code):
    if code == "perm":
        return (80, 40, 110, 255)
    n, u = int(code[:-1]), code[-1]
    if u in "mh":
        return LAMP if u == "m" or n < 6 else ORANGE
    if n <= 3:
        return ORANGE
    if n <= 14:
        return RED
    return DARKRED


def term_icon(code, selected):
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if selected:
        d.rounded_rectangle([0, 2, 31, 29], 8, fill=GREEN)
    d.rounded_rectangle([2, 4, 29, 27], 6, fill=term_color(code))
    base = finish(img)
    label = term_label(code)
    scale = 3 if label == "∞" else 2
    y = 11 if scale == 2 else 10
    label_px(base, label, OUTLINE, y + 1, scale)
    label_px(base, label, WHITE, y, scale)
    return base


def other_icon(selected):
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if selected:
        d.rounded_rectangle([0, 2, 31, 29], 8, fill=GREEN)
    d.rounded_rectangle([2, 4, 29, 27], 6, fill=PLUM)
    clock(d, PLUM, K)
    return finish(img)



# ---------------------------------------------------------------- шрифт и подсказки

ASCENT = int(os.environ.get("ASCENT", "13"))


def build_tooltip():
    d = f"{A}/textures/gui/sprites/tooltip"
    os.makedirs(d, exist_ok=True)
    bg = Image.new("RGBA", (100, 100), (0, 0, 0, 0))
    for y in range(8, 92):
        t = (y - 8) / 83
        col = mix((26, 20, 36), (18, 14, 26), t)
        for x in range(8, 92):
            bg.putpixel((x, y), col[:3] + (242,))
    # скруглённые углы
    for (cx, cy) in ((8, 8), (91, 8), (8, 91), (91, 91)):
        bg.putpixel((cx, cy), (0, 0, 0, 0))
    bg.save(f"{d}/moderation_background.png")
    fr = Image.new("RGBA", (100, 100), (0, 0, 0, 0))
    for y in range(9, 91):
        t = (y - 9) / 81
        col = mix(MELON, RIND, t)
        a = 210
        fr.putpixel((9, y), col[:3] + (a,))
        fr.putpixel((90, y), col[:3] + (a,))
    for x in range(10, 90):
        fr.putpixel((x, 9), MELON[:3] + (230,))
        fr.putpixel((x, 90), RIND[:3] + (170,))
    for (cx, cy) in ((9, 9), (90, 9), (9, 90), (90, 90)):
        fr.putpixel((cx, cy), (0, 0, 0, 0))
    fr.save(f"{d}/moderation_frame.png")
    meta_bg = {"gui": {"scaling": {"type": "nine_slice", "width": 100, "height": 100, "border": 9}}}
    meta_fr = {"gui": {"scaling": {"type": "nine_slice", "width": 100, "height": 100, "border": 10, "stretch_inner": True}}}
    json.dump(meta_bg, open(f"{d}/moderation_background.png.mcmeta", "w"), indent=2)
    json.dump(meta_fr, open(f"{d}/moderation_frame.png.mcmeta", "w"), indent=2)



def build_icons():
    os.makedirs(f"{A}/textures/item/moderation", exist_ok=True)
    os.makedirs(f"{A}/models/item/moderation", exist_ok=True)
    os.makedirs(f"{A}/items/moderation", exist_ok=True)
    for code in TERMS:
        ICONS[f"term_{code}"] = term_icon(code, False)
        ICONS[f"term_{code}_sel"] = term_icon(code, True)
    ICONS["term_other"] = other_icon(False)
    ICONS["term_other_sel"] = other_icon(True)
    for name, im in ICONS.items():
        im.save(f"{A}/textures/item/moderation/{name}.png")
        with open(f"{A}/models/item/moderation/{name}.json", "w") as f:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"arbuzik:item/moderation/{name}"}}, f, indent=2)
        with open(f"{A}/items/moderation/{name}.json", "w") as f:
            json.dump({"model": {"type": "minecraft:model", "model": f"arbuzik:item/moderation/{name}"}}, f, indent=2)
    sheet = Image.new("RGBA", (12 * 72, ((len(ICONS) + 11) // 12) * 72), (30, 24, 41, 255))
    for k, (n, im) in enumerate(ICONS.items()):
        sheet.alpha_composite(im.resize((64, 64), Image.NEAREST), ((k % 12) * 72 + 4, (k // 12) * 72 + 4))
    sheet.save("/tmp/moderation_icons.png")


def build_font():
    os.makedirs(f"{A}/font", exist_ok=True)
    providers = [{"type": "space", "advances": {"": -1, "": -8, "": -169, "": 13}}]
    for k, name in enumerate(("rules", "term", "check")):
        for j, side in enumerate("lr"):
            providers.append({"type": "bitmap", "file": f"arbuzik:font/moderation/{name}_{side}.png",
                              "height": H, "ascent": ASCENT, "chars": [chr(0xE000 + k * 2 + j)]})
    with open(f"{A}/font/moderation.json", "w", encoding="utf-8") as f:
        json.dump({"providers": providers}, f, indent=2, ensure_ascii=True)


def build_pack():
    with open(f"{ROOT}/pack.mcmeta", "w", encoding="utf-8") as f:
        json.dump({"pack": {"description": "Arbuzik Land — модерация", "pack_format": 75,
                            "min_format": 75, "max_format": 75}}, f, indent=2, ensure_ascii=False)
    ICONS["confirm"].resize((128, 128), Image.NEAREST).save(f"{ROOT}/pack.png")


OWN = ["font/moderation.json", "textures/font/moderation", "textures/item/moderation", "models/item/moderation",
       "items/moderation", "textures/gui/sprites/tooltip/moderation_background.png",
       "textures/gui/sprites/tooltip/moderation_background.png.mcmeta",
       "textures/gui/sprites/tooltip/moderation_frame.png", "textures/gui/sprites/tooltip/moderation_frame.png.mcmeta"]


if __name__ == "__main__":
    if os.path.isdir(ROOT):
        shutil.rmtree(ROOT)
    os.makedirs(f"{A}/textures/font/moderation", exist_ok=True)
    bg_rules(); bg_term(); bg_check()
    build_icons(); build_font(); build_tooltip(); build_pack()
    if len(sys.argv) > 1:
        dst = os.path.join(sys.argv[1], "assets/arbuzik")
        for rel in OWN:
            src, out = os.path.join(A, rel), os.path.join(dst, rel)
            if os.path.isdir(out):
                shutil.rmtree(out)
            os.makedirs(os.path.dirname(out), exist_ok=True)
            (shutil.copytree if os.path.isdir(src) else shutil.copy2)(src, out)
        print("скопировано в", dst)
    print(len(ICONS), "кнопок, фоны: rules/term/check")
