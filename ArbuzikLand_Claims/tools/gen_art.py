"""Рисует ресурсы меню привата (ArbuzikLand_Claims): фон окна как «буквы» шрифта arbuzik:claims,
кнопки 32×32 (модели arbuzik:claims/*) и значки для надписи над хотбаром.

Запуск из ArbuzikLand_Claims/:  python3 tools/gen_art.py [путь к client-mod/src/main/resources]
Результат: resourcepack/ и, если указан путь, копия СВОИХ файлов (claims*) в ресурсы мода — чужие не трогаем.
Стиль и палитра — как у аукциона (ArbuzikLand_Auction/tools/gen_art.py). Нужен Pillow.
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
            part.save(f"{A}/textures/font/claims/{name}_{'lr'[k]}.png")
        self.im.save(f"/tmp/claims_bg_{name}.png")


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




def bg_main():
    c = panel()
    # верхний ряд: кнопки настроек, по центру — «визитка» привата
    _, ry = slot_xy(2)
    c.rr(slot_xy(2)[0] - 4, ry - 3, slot_xy(6)[0] + 20, ry + 19, 6, fill=BAR, outline=BAR_EDGE)
    for i, col in {2: RIND, 3: MELON, 5: PLUM, 6: LAMP}.items():
        c.pad(i, col)
    c.slot(4, edge=RIND, light=CREAM, fill=mix(SLOT, RIND, 0.08), big=True)
    # подпись к участникам: человечки и линия
    people_icon(c, 9, 42)
    for x in range(22 * S, (W - 10) * S):
        t = (x / S - 22) / (W - 32)
        c.im.putpixel((x, 46 * S), alpha(mix(RIND, PANEL, t), 1))
    # участники: утопленная панель на три ряда
    x0, y0 = slot_xy(18)
    x1, y1 = slot_xy(44)
    c.rr(x0 - 3, y0 - 3, x1 + 19, 107, 5, fill=mix(PANEL, SLOT, 0.55), outline=mix(BORDER, RIND, 0.25))
    for i in range(18, 45):
        c.slot(i, edge=mix(SLOT_EDGE, RIND, 0.15))
    # нижняя панель
    c.rr(4, 106, W - 4, 126, 6, fill=BAR, outline=BAR_EDGE)
    for i, col in {45: BAD, 48: RIND, 49: PLUM, 50: RIND}.items():
        c.pad(i, col)
    c.save("main")


def people_icon(c, x, y):
    """Двое человечков 11×8 перед линией «Участники»."""
    rows = [
        "..aa...bb..",
        "..aa...bb..",
        "...........",
        ".aaaa.bbbb.",
        "aaaaaabbbbb",
        "aaaaaabbbbb",
    ]
    pal = {"a": RIND, "b": LAMP}
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch in pal:
                c.d.rectangle([(x + i) * S, (y + j) * S, (x + i) * S + S - 1, (y + j) * S + S - 1], fill=pal[ch])


EMERALD = (60, 220, 120, 255)
DEMERALD = (20, 140, 70, 255)
STONE = (125, 125, 135, 255)
DSTONE = (95, 95, 108, 255)


@icon("info")
def _(d, img):
    # изумрудная руда
    d.rectangle([3, 3, 28, 28], fill=STONE)
    for (x, y) in ((5, 6), (14, 4), (21, 9), (7, 17), (17, 19), (24, 22), (11, 25)):
        d.rectangle([x, y, x + 1, y + 1], fill=FLAT(DSTONE))
    for (x, y, w, h) in ((7, 7, 5, 4), (17, 13, 6, 5), (8, 20, 4, 4), (20, 22, 4, 3)):
        d.rectangle([x, y, x + w, y + h], fill=EMERALD)
        d.rectangle([x, y + h - 1, x + w, y + h], fill=FLAT(DEMERALD))


@icon("add")
def _(d, img):
    # человечек и «+»
    d.ellipse([5, 4, 15, 14], fill=LAMP)
    d.rounded_rectangle([2, 15, 18, 28], 5, fill=BLUE)
    d.rounded_rectangle([18, 15, 30, 19], 1, fill=GREEN)
    d.rounded_rectangle([22, 11, 26, 23], 1, fill=GREEN)


@icon("add_slot")
def _(d, img):
    col = (95, 80, 120, 255)
    d.rounded_rectangle([13, 6, 18, 25], 2, fill=col)
    d.rounded_rectangle([6, 13, 25, 18], 2, fill=col)


def sword(d, flip, blade, hilt):
    f = (lambda x, y: (31 - x, y)) if flip else (lambda x, y: (x, y))
    d.line([f(4, 4), f(21, 21)], fill=blade, width=4)
    d.polygon([f(2, 2), f(7, 3), f(3, 7)], fill=blade)
    d.line([f(16, 25), f(25, 16)], fill=hilt, width=3)
    d.line([f(22, 22), f(28, 28)], fill=FLAT(DBROWN), width=3)


@icon("pvp_on")
def _(d, img):
    sword(d, False, LGRAY, GOLD)
    sword(d, True, LGRAY, GOLD)


def shield(d, col, dark):
    d.polygon([(5, 4), (16, 1), (27, 4), (27, 15), (16, 30), (5, 15)], fill=col)
    d.polygon([(16, 1), (27, 4), (27, 15), (16, 30)], fill=FLAT(dark))


@icon("pvp_off")
def _(d, img):
    shield(d, GREEN, DGREEN)
    d.line([10, 15, 14, 20, 22, 10], fill=FLAT(WHITE), width=3, joint="curve")


def eye(d, open_):
    if open_:
        d.ellipse([2, 8, 29, 24], fill=WHITE)
        d.ellipse([10, 9, 21, 23], fill=PURPLE)
        d.ellipse([13, 12, 18, 20], fill=FLAT(K))
        d.rectangle([15, 13, 16, 14], fill=FLAT(WHITE))
    else:
        d.arc([2, 4, 29, 22], 20, 160, fill=LGRAY, width=3)
        for x in (7, 15, 23):
            d.line([x, 21, x - 1 if x < 15 else (x + 1 if x > 15 else x), 26], fill=LGRAY, width=2)


@icon("bounds_on")
def _(d, img):
    # пунктирная рамка и открытый глаз
    for x in range(1, 31, 6):
        d.rectangle([x, 1, x + 3, 2], fill=GREEN)
        d.rectangle([x, 29, x + 3, 30], fill=GREEN)
    for y in range(1, 31, 6):
        d.rectangle([1, y, 2, y + 3], fill=GREEN)
        d.rectangle([29, y, 30, y + 3], fill=GREEN)
    eye(d, True)


@icon("bounds_off")
def _(d, img):
    for x in range(1, 31, 6):
        d.rectangle([x, 1, x + 3, 2], fill=GRAY)
        d.rectangle([x, 29, x + 3, 30], fill=GRAY)
    for y in range(1, 31, 6):
        d.rectangle([1, y, 2, y + 3], fill=GRAY)
        d.rectangle([29, y, 30, y + 3], fill=GRAY)
    eye(d, False)


@icon("rename")
def _(d, img):
    # бирка
    d.polygon([(2, 16), (10, 7), (29, 7), (29, 25), (10, 25)], fill=LAMP)
    d.ellipse([7, 14, 11, 18], fill=(0, 0, 0, 0))
    for y in (12, 16, 20):
        d.line([15, y, 25 if y != 20 else 21, y], fill=FLAT(DGOLD), width=1)


@icon("close")
def _(d, img):
    d.rounded_rectangle([2, 2, 29, 29], 6, fill=RED)
    d.line([9, 9, 22, 22], fill=FLAT(WHITE), width=4)
    d.line([22, 9, 9, 22], fill=FLAT(WHITE), width=4)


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


@icon("help")
def _(d, img):
    d.polygon([(2, 6), (15, 5), (15, 28), (2, 28)], fill=PURPLE)
    d.polygon([(16, 5), (29, 6), (29, 28), (16, 28)], fill=PURPLE)
    d.rectangle([4, 7, 14, 25], fill=WHITE)
    d.rectangle([17, 7, 27, 25], fill=WHITE)
    for y in (10, 14, 18, 22):
        d.line([6, y, 12, y], fill=FLAT(LGRAY))
        d.line([19, y, 25, y], fill=FLAT(LGRAY))


def build_icons():
    os.makedirs(f"{A}/textures/item/claims", exist_ok=True)
    os.makedirs(f"{A}/models/item/claims", exist_ok=True)
    os.makedirs(f"{A}/items/claims", exist_ok=True)
    for name, im in ICONS.items():
        im.save(f"{A}/textures/item/claims/{name}.png")
        with open(f"{A}/models/item/claims/{name}.json", "w") as f:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"arbuzik:item/claims/{name}"}}, f, indent=2)
        with open(f"{A}/items/claims/{name}.json", "w") as f:
            json.dump({"model": {"type": "minecraft:model", "model": f"arbuzik:item/claims/{name}"}}, f, indent=2)
    sheet = Image.new("RGBA", (12 * 72, ((len(ICONS) + 11) // 12) * 72), (30, 24, 41, 255))
    for k, (n, im) in enumerate(ICONS.items()):
        sheet.alpha_composite(im.resize((64, 64), Image.NEAREST), ((k % 12) * 72 + 4, (k // 12) * 72 + 4))
    sheet.save("/tmp/claims_icons.png")


def small_icons():
    """Значки 9×9 для надписи над хотбаром: вход в приват и выход из него."""
    d = f"{A}/textures/font/claims"
    enter = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
    rows = ["...ggg...", "..gGGGg..", ".gGGWGGg.", "gGGGGGGGg", "gGGGGGGGg", ".gGGGGGg.", "..gGGGg..", "...gGg...", "....g...."]
    pal = {"g": (20, 140, 70, 255), "G": EMERALD, "W": (220, 255, 230, 255)}
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch in pal:
                enter.putpixel((x, y), pal[ch])
    enter.save(f"{d}/enter.png")
    leave = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
    rows = ["....l....", "...ll....", "..lllllll", ".llllllll", "..lllllll", "...ll....", "....l....", ".........", "........."]
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch == "l":
                leave.putpixel((x, y), LAMP)
    leave.save(f"{d}/leave.png")


def build_font():
    os.makedirs(f"{A}/font", exist_ok=True)
    providers = [{"type": "space", "advances": {"\uF000": -1, "\uF001": -8, "\uF002": -169, "\uF003": 13}}]
    for j, side in enumerate("lr"):
        providers.append({"type": "bitmap", "file": f"arbuzik:font/claims/main_{side}.png",
                          "height": H, "ascent": ASCENT, "chars": [chr(0xE000 + j)]})
    providers.append({"type": "bitmap", "file": "arbuzik:font/claims/enter.png", "height": 9, "ascent": 8, "chars": ["\ue010"]})
    providers.append({"type": "bitmap", "file": "arbuzik:font/claims/leave.png", "height": 9, "ascent": 8, "chars": ["\ue011"]})
    with open(f"{A}/font/claims.json", "w", encoding="utf-8") as f:
        json.dump({"providers": providers}, f, indent=2, ensure_ascii=True)


ASCENT = int(os.environ.get("ASCENT", "13"))


def build_pack():
    with open(f"{ROOT}/pack.mcmeta", "w", encoding="utf-8") as f:
        json.dump({"pack": {"description": "Arbuzik Land — меню привата", "pack_format": 75,
                            "min_format": 75, "max_format": 75}}, f, indent=2, ensure_ascii=False)
    ICONS["info"].resize((128, 128), Image.NEAREST).save(f"{ROOT}/pack.png")


def copy_to_mod(res):
    """Копируем только свои файлы (claims*), рисунки аукциона, рыбалки и чата не трогаем."""
    dst = os.path.join(res, "assets/arbuzik")
    n = 0
    for root, _, files in os.walk(A):
        for fn in files:
            src = os.path.join(root, fn)
            rel = os.path.relpath(src, A)
            if "claims" not in rel:
                continue
            out = os.path.join(dst, rel)
            os.makedirs(os.path.dirname(out), exist_ok=True)
            shutil.copy2(src, out)
            n += 1
    print("скопировано в мод:", n, "файлов")


if __name__ == "__main__":
    if os.path.isdir(ROOT):
        shutil.rmtree(ROOT)
    os.makedirs(f"{A}/textures/font/claims", exist_ok=True)
    bg_main()
    small_icons()
    build_icons(); build_font(); build_pack()
    if len(sys.argv) > 1:
        copy_to_mod(sys.argv[1])
    print(len(ICONS), "кнопок, фон: main")
