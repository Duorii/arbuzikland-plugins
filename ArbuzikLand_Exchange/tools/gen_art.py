"""Рисует ресурсы биржи ломтиков: фоны окон (как «буквы» шрифта), кнопки 32×32, стиль подсказок.
Основа — генератор аукциона (тот же стиль), но свои фоны, значки и шрифт arbuzik:exchange.

Запуск из ArbuzikLand_Exchange/:  python3 tools/gen_art.py [путь к client-mod/src/main/resources]
Результат: resourcepack/ (готовый ресурспак) и, если указан путь, копия СВОИХ файлов (exchange*)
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
            part.save(f"{A}/textures/font/exchange/{name}_{'lr'[k]}.png")
        self.im.save(f"/tmp/exchange_bg_{name}.png")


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


def bg_grid():
    c = panel()
    for i in range(45):
        c.slot(i)
    # нижняя панель кнопок
    c.rr(4, 104, W - 4, 126, 6, fill=BAR, outline=BAR_EDGE)
    colors = {45: RIND, 46: LAMP, 47: LAMP, 48: MELON, 49: RIND, 50: COIN, 51: RIND, 52: COIN, 53: RIND}
    for i, col in colors.items():
        c.pad(i, col)
    c.save("grid")


def bg_deal():
    c = panel()
    c.slot(13, edge=MELON, light=CREAM, fill=mix(SLOT, MELON, 0.06), big=True)
    c.track(28, 34, RIND)
    for i in (28, 29, 30):
        c.pad(i, BAD)
    for i in (32, 33, 34):
        c.pad(i, RIND)
    c.pad(31, COIN)
    c.pad(38, LAMP)
    c.slot(40, edge=RIND, light=CREAM, fill=mix(SLOT, RIND, 0.08), big=True)
    c.pad(42, BAD)
    c.pad(49, COIN)
    c.save("deal")


def bg_create():
    c = panel()
    # выбор: продаю / покупаю и заявка посередине
    c.pad(11, MELON)
    c.pad(15, COIN)
    c.slot(13, edge=LAMP, light=CREAM, fill=mix(SLOT, LAMP, 0.05), big=True)
    # курс (ряд 2) и количество (ряд 3)
    c.track(18, 26, COIN)
    for i in (18, 19, 20, 21):
        c.pad(i, BAD)
    for i in (23, 24, 25, 26):
        c.pad(i, RIND)
    c.pad(22, COIN)
    c.track(27, 35, MELON)
    c.pad(27, LAMP)
    for i in (28, 29, 30):
        c.pad(i, BAD)
    for i in (32, 33, 34):
        c.pad(i, RIND)
    c.pad(31, MELON)
    c.pad(35, LAMP)
    c.slot(40, edge=RIND, light=CREAM, fill=mix(SLOT, RIND, 0.08), big=True)
    c.pad(45, RIND)
    c.pad(49, COIN)
    c.pad(53, PLUM)
    c.save("create")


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


@icon("prev")
def _(d, img): arrow(d, RIND, True)


@icon("next")
def _(d, img): arrow(d, RIND, False)


@icon("prev_off")
def _(d, img): arrow(d, (70, 60, 84, 255), True)


@icon("next_off")
def _(d, img): arrow(d, (70, 60, 84, 255), False)


@icon("sort")
def _(d, img):
    d.rounded_rectangle([3, 5, 21, 9], 1, fill=MELON)
    d.rounded_rectangle([3, 13, 17, 17], 1, fill=LAMP)
    d.rounded_rectangle([3, 21, 12, 25], 1, fill=RIND)
    d.rectangle([24, 4, 27, 20], fill=CREAM)
    d.polygon([(20, 19), (31, 19), (25.5, 28)], fill=CREAM)


@icon("filter")
def _(d, img):
    d.polygon([(2, 4), (29, 4), (19, 16), (19, 27), (12, 23), (12, 16)], fill=LAMP)
    d.rectangle([3, 5, 28, 7], fill=FLAT(shade(LAMP, 0.4)))
    d.point([(14, 19), (16, 21)], fill=FLAT(DGOLD))


@icon("my")
def _(d, img):
    # ящик с арбузом: «мои товары»
    d.rectangle([3, 13, 28, 28], fill=BROWN)
    d.rectangle([3, 13, 28, 15], fill=DBROWN)
    d.line([3, 21, 28, 21], fill=FLAT(DBROWN))
    d.rectangle([13, 17, 18, 22], fill=GOLD)
    d.ellipse([8, 2, 23, 14], fill=DGREEN)
    d.arc([8, 2, 23, 14], 200, 340, fill=FLAT(GREEN))
    for x in (11, 15, 19):
        d.line([x, 4, x - 1, 12], fill=FLAT(GREEN))


@icon("refresh")
def _(d, img):
    d.arc([4, 4, 27, 27], 200, 340, fill=RIND, width=4)
    d.arc([4, 4, 27, 27], 20, 160, fill=RIND, width=4)
    d.polygon([(22, 3), (30, 10), (21, 13)], fill=RIND)
    d.polygon([(9, 28), (1, 21), (10, 18)], fill=RIND)


@icon("info")
def _(d, img):
    d.polygon([(2, 6), (15, 5), (15, 28), (2, 28)], fill=PURPLE)
    d.polygon([(16, 5), (29, 6), (29, 28), (16, 28)], fill=PURPLE)
    d.rectangle([4, 7, 14, 25], fill=WHITE)
    d.rectangle([17, 7, 27, 25], fill=WHITE)
    for y in (10, 14, 18, 22):
        d.line([6, y, 12, y], fill=FLAT(LGRAY))
        d.line([19, y, 25, y], fill=FLAT(LGRAY))


@icon("wallet")
def _(d, img):
    d.rounded_rectangle([2, 9, 27, 28], 3, fill=BROWN)
    d.rounded_rectangle([18, 15, 30, 23], 2, fill=DBROWN)
    d.ellipse([21, 17, 25, 21], fill=GOLD)
    d.ellipse([6, 1, 17, 12], fill=GOLD)
    d.rectangle([10, 4, 13, 9], fill=FLAT(DGOLD))


@icon("back")
def _(d, img):
    d.arc([6, 6, 29, 27], 270, 90, fill=CREAM, width=4)
    d.rectangle([10, 6, 18, 9], fill=CREAM)
    d.rectangle([10, 24, 18, 27], fill=CREAM)
    d.polygon([(2, 7.5), (11, 0), (11, 15)], fill=CREAM)


def badge(d, color):
    d.rounded_rectangle([2, 2, 29, 29], 6, fill=color)


@icon("confirm")
def _(d, img):
    badge(d, GREEN)
    d.line([8, 16, 13, 22, 24, 9], fill=FLAT(WHITE), width=4, joint="curve")


@icon("confirm_off")
def _(d, img):
    badge(d, GRAY)
    d.line([8, 16, 13, 22, 24, 9], fill=FLAT(LGRAY), width=4, joint="curve")


@icon("cancel")
def _(d, img):
    badge(d, RED)
    d.line([9, 9, 22, 22], fill=FLAT(WHITE), width=4)
    d.line([22, 9, 9, 22], fill=FLAT(WHITE), width=4)


@icon("max")
def _(d, img):
    for k, col in enumerate((LAMP, COIN)):
        y = 14 - k * 9
        d.polygon([(4, y + 12), (15.5, y), (27, y + 12), (27, y + 17), (15.5, y + 6), (4, y + 17)], fill=col)


@icon("coin")
def _(d, img):
    d.ellipse([3, 3, 28, 28], fill=GOLD)
    d.ellipse([7, 7, 24, 24], fill=COIN)
    # долька арбуза на монете
    d.pieslice([10, 6, 22, 21], 0, 180, fill=FLAT(DGOLD))
    d.pieslice([11, 6, 21, 19], 0, 180, fill=FLAT(shade(GOLD, 0.45)))


@icon("empty")
def _(d, img):
    # сонная долька арбуза
    d.pieslice([1, -10, 30, 25], 0, 180, fill=DGREEN)
    d.pieslice([2, -10, 29, 23], 0, 180, fill=GREEN)
    d.pieslice([4, -10, 27, 21], 0, 180, fill=WHITE)
    d.pieslice([5, -10, 26, 20], 0, 180, fill=MELON)
    d.rectangle([0, 0, 31, 5], fill=(0, 0, 0, 0))
    d.line([9, 10, 12, 10], fill=FLAT(K))
    d.line([18, 10, 21, 10], fill=FLAT(K))
    d.point([(15, 14), (16, 14)], fill=FLAT(K))
    for x, y, s in ((22, 0, 3), (27, 1, 2)):
        d.line([x, y, x + s, y, x, y + s, x + s, y + s], fill=FLAT(CREAM))


# ---------------------------------------------------------------- значки биржи

def slice_px(d, x0, y0, x1, y1):
    """Долька арбуза (полукруг вниз) в прямоугольнике: корка, белое, мякоть, семечки."""
    w, h = x1 - x0, y1 - y0
    d.pieslice([x0, y0 - h, x1, y1], 0, 180, fill=DGREEN)
    d.pieslice([x0 + 1, y0 - h, x1 - 1, y1 - 2], 0, 180, fill=GREEN)
    d.pieslice([x0 + 2, y0 - h, x1 - 2, y1 - 3], 0, 180, fill=WHITE)
    d.pieslice([x0 + 3, y0 - h, x1 - 3, y1 - 4], 0, 180, fill=MELON)
    cx = (x0 + x1) // 2
    for dx, dy in ((-w // 5, h // 4), (w // 5, h // 4), (0, h // 2)):
        if h >= 8:
            d.point([(cx + dx, y0 + dy + 1)], fill=FLAT(K))


def coin_px(d, x0, y0, s):
    d.ellipse([x0, y0, x0 + s, y0 + s], fill=GOLD)
    d.ellipse([x0 + 2, y0 + 2, x0 + s - 2, y0 + s - 2], fill=COIN)
    d.rectangle([x0 + s // 2 - 1, y0 + 3, x0 + s // 2, y0 + s - 3], fill=FLAT(DGOLD))


def mine_badge(d):
    d.ellipse([21, 0, 31, 10], fill=RIND)
    d.line([23, 5, 25, 7, 29, 3], fill=FLAT(WHITE), width=2)


@icon("slices")
def _(d, img):
    slice_px(d, 2, 16, 22, 28)
    slice_px(d, 6, 10, 26, 22)
    slice_px(d, 10, 4, 30, 16)


@icon("order_sell")
def _(d, img):
    slice_px(d, 1, 6, 31, 26)


@icon("order_sell_mine")
def _(d, img):
    slice_px(d, 1, 8, 29, 27)
    mine_badge(d)


def bag(d):
    """Стопки монет: «покупаю ломтики за монеты»."""
    for x, n in ((3, 3), (15, 5)):
        for k in range(n):
            y = 24 - k * 4
            d.ellipse([x, y, x + 13, y + 6], fill=DGOLD)
            d.ellipse([x, y - 1, x + 13, y + 4], fill=GOLD)
    d.ellipse([15, 7, 28, 12], fill=COIN)
    d.point([(21, 9), (22, 9)], fill=FLAT(DGOLD))


@icon("order_buy")
def _(d, img): bag(d)


@icon("order_buy_mine")
def _(d, img):
    bag(d)
    mine_badge(d)


@icon("side_sell")
def _(d, img):
    # долька → монета
    slice_px(d, 0, 2, 18, 13)
    coin_px(d, 15, 15, 15)
    d.polygon([(3, 20), (9, 20), (9, 17), (14, 23), (9, 29), (9, 26), (3, 26)], fill=CREAM)


@icon("side_buy")
def _(d, img):
    # монета → долька
    coin_px(d, 1, 1, 14)
    slice_px(d, 13, 18, 31, 29)
    d.polygon([(18, 4), (24, 4), (24, 1), (29, 7), (24, 13), (24, 10), (18, 10)], fill=CREAM)


@icon("cat_slices")
def _(d, img):
    # раздел «Ломтики»: папка-вкладка с долькой
    d.rounded_rectangle([2, 6, 14, 11], 2, fill=PINK)
    d.rounded_rectangle([2, 9, 29, 29], 3, fill=MELON)
    d.rectangle([4, 12, 27, 13], fill=FLAT(shade(MELON, 0.35)))
    slice_px(d, 7, 15, 25, 26)


@icon("cat_coins")
def _(d, img):
    # раздел «Монеты»: папка-вкладка с монетой
    d.rounded_rectangle([2, 6, 14, 11], 2, fill=GOLD)
    d.rounded_rectangle([2, 9, 29, 29], 3, fill=DGOLD)
    d.rectangle([4, 12, 27, 13], fill=FLAT(shade(DGOLD, 0.35)))
    coin_px(d, 9, 14, 13)


@icon("rate")
def _(d, img):
    # график курса: растущая линия над столбиками
    d.rectangle([3, 26, 29, 28], fill=LGRAY)
    for x, h, col in ((5, 6, MELON), (11, 10, LAMP), (17, 8, MELON), (23, 15, RIND)):
        d.rectangle([x, 26 - h, x + 4, 25], fill=col)
    d.line([4, 17, 11, 11, 17, 14, 27, 4], fill=FLAT(CREAM), width=2)
    d.polygon([(23, 3), (29, 2), (28, 8)], fill=CREAM)


@icon("create")
def _(d, img):
    d.polygon([(4, 3), (21, 3), (27, 9), (27, 29), (4, 29)], fill=WHITE)
    d.polygon([(21, 3), (27, 9), (21, 9)], fill=LGRAY)
    for y in (13, 17, 21):
        d.line([8, y, 18, y], fill=FLAT(LGRAY))
    d.ellipse([16, 16, 31, 31], fill=GREEN)
    d.rectangle([22, 19, 25, 28], fill=FLAT(WHITE))
    d.rectangle([19, 22, 28, 25], fill=FLAT(WHITE))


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


def step_icon(sign, n, color):
    label = (sign + ("1K" if n == 1000 else str(n)))
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([2, 4, 29, 27], 6, fill=color)
    base = finish(img)
    # текст поверх объёма: белый с тёмной тенью
    text_px(base, label, OUTLINE, 12)
    text_px(base, label, WHITE, 11)
    return base


def build_icons():
    os.makedirs(f"{A}/textures/item/exchange", exist_ok=True)
    os.makedirs(f"{A}/models/item/exchange", exist_ok=True)
    os.makedirs(f"{A}/items/exchange", exist_ok=True)
    steps = [1, 10, 64, 100, 1000]
    for n in steps:
        ICONS[f"plus_{n}"] = step_icon("+", n, GREEN)
        ICONS[f"minus_{n}"] = step_icon("-", n, RED)
    for name, im in ICONS.items():
        im.save(f"{A}/textures/item/exchange/{name}.png")
        with open(f"{A}/models/item/exchange/{name}.json", "w") as f:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"arbuzik:item/exchange/{name}"}}, f, indent=2)
        with open(f"{A}/items/exchange/{name}.json", "w") as f:
            json.dump({"model": {"type": "minecraft:model", "model": f"arbuzik:item/exchange/{name}"}}, f, indent=2)
    sheet = Image.new("RGBA", (12 * 72, ((len(ICONS) + 11) // 12) * 72), (30, 24, 41, 255))
    for k, (n, im) in enumerate(ICONS.items()):
        sheet.alpha_composite(im.resize((64, 64), Image.NEAREST), ((k % 12) * 72 + 4, (k // 12) * 72 + 4))
    sheet.save("/tmp/exchange_icons.png")


# ---------------------------------------------------------------- шрифт и подсказки

def build_font():
    os.makedirs(f"{A}/font", exist_ok=True)
    providers = [{"type": "space", "advances": {"\uF000": -1, "\uF001": -8, "\uF002": -169, "\uF003": 13}}]
    for k, name in enumerate(("grid", "deal", "create")):
        for j, side in enumerate("lr"):
            providers.append({"type": "bitmap", "file": f"arbuzik:font/exchange/{name}_{side}.png",
                              "height": H, "ascent": ASCENT, "chars": [chr(0xE000 + k * 2 + j)]})
    with open(f"{A}/font/exchange.json", "w", encoding="utf-8") as f:
        json.dump({"providers": providers}, f, indent=2, ensure_ascii=True)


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
    bg.save(f"{d}/exchange_background.png")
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
    fr.save(f"{d}/exchange_frame.png")
    meta_bg = {"gui": {"scaling": {"type": "nine_slice", "width": 100, "height": 100, "border": 9}}}
    meta_fr = {"gui": {"scaling": {"type": "nine_slice", "width": 100, "height": 100, "border": 10, "stretch_inner": True}}}
    json.dump(meta_bg, open(f"{d}/exchange_background.png.mcmeta", "w"), indent=2)
    json.dump(meta_fr, open(f"{d}/exchange_frame.png.mcmeta", "w"), indent=2)


def build_pack():
    with open(f"{ROOT}/pack.mcmeta", "w", encoding="utf-8") as f:
        json.dump({"pack": {"description": "Arbuzik Land — биржа ломтиков", "pack_format": 75,
                            "min_format": 75, "max_format": 75}}, f, indent=2, ensure_ascii=False)
    ICONS["empty"].resize((128, 128), Image.NEAREST).save(f"{ROOT}/pack.png")


OWN = ["font/exchange.json", "textures/font/exchange", "textures/item/exchange", "models/item/exchange",
       "items/exchange", "textures/gui/sprites/tooltip/exchange_background.png",
       "textures/gui/sprites/tooltip/exchange_background.png.mcmeta",
       "textures/gui/sprites/tooltip/exchange_frame.png", "textures/gui/sprites/tooltip/exchange_frame.png.mcmeta"]


if __name__ == "__main__":
    if os.path.isdir(ROOT):
        shutil.rmtree(ROOT)
    os.makedirs(f"{A}/textures/font/exchange", exist_ok=True)
    bg_grid(); bg_deal(); bg_create()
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
    print(len(ICONS), "кнопок, фоны: grid/deal/create")
