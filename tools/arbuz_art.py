"""Общая «кисть» рисованных меню Arbuzik Land (фоны окон-сундуков, кнопки 32×32, шрифт-фон).

Стиль тот же, что у аукциона (ArbuzikLand_Auction/tools/gen_art.py): окно мода, арбузная полоска,
ячейки с бликом, цветные «подушки» под кнопки, объёмные пиксельные иконки с тёмным контуром.
Используют: ArbuzikLand_Exchange/tools/gen_art.py, ArbuzikLand_Ranks/tools/gen_art.py.
"""
import json
import math
import os
import shutil

from PIL import Image, ImageDraw

S = 2                     # фон детальнее пикселя интерфейса в 2 раза
W, H = 176, 126           # фон закрывает окно сундука 9×6 от верха до конца 6-го ряда
ASCENT = 13               # проверено на аукционе: ложится ровно в рамку окна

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
PLUM = (192, 140, 255, 255)
SKY = (127, 200, 255, 255)

N = 32
OUTLINE = (30, 16, 38, 255)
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
STEEL = (200, 210, 225, 255)
DSTEEL = (120, 130, 150, 255)
PURPLE = (160, 120, 240, 255)
PAPER = (240, 226, 196, 255)
DPAPER = (196, 170, 130, 255)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


def alpha(c, a):
    return c[:3] + (round(255 * a),)


def shade(c, k):
    r, g, b = c[:3]
    if k > 0:
        return (int(r + (255 - r) * k), int(g + (255 - g) * k), int(b + (255 - b) * k), 255)
    k = -k
    return (int(r * (1 - k)), int(g * (1 - k)), int(b * (1 - k)), 255)


def FLAT(c):
    """Цвет, который finish() не трогает (детали поверх объёма)."""
    return (c[0], c[1], c[2], 254)


def slot_xy(i):
    return 8 + (i % 9) * 18, 18 + (i // 9) * 18


# ---------------------------------------------------------------- фоны окон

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
        for y in range(max(0, int((cy - ry) * S)), min(H * S, int((cy + ry) * S))):
            for x in range(max(0, int((cx - rx) * S)), min(W * S, int((cx + rx) * S))):
                dx = (x / S - cx) / rx
                dy = (y / S - cy) / ry
                d = dx * dx + dy * dy
                if d >= 1 or px[x, y][3] == 0:
                    continue
                k = (1 - d) ** 2 * strength
                r, g, b, a = px[x, y]
                px[x, y] = (round(r + (color[0] - r) * k), round(g + (color[1] - g) * k), round(b + (color[2] - b) * k), a)

    def hole(self, x, y):
        """Ячейка 16×16 под предмет — прозрачная, чтобы рисунок не закрывал предмет."""
        self.d.rectangle([x * S, y * S, (x + 16) * S - 1, (y + 16) * S - 1], fill=(0, 0, 0, 0))

    def slot(self, i, edge=SLOT_EDGE, light=SLOT_LIGHT, fill=SLOT, big=False):
        x, y = slot_xy(i)
        if big:
            self.blend_rr(x - 5, y - 5, x + 21, y + 21, 7, alpha(edge, 0.18))
            self.rr(x - 3, y - 3, x + 19, y + 19, 5, fill=mix(fill, edge, 0.10), outline=edge)
        self.rr(x - 1, y - 1, x + 17, y + 17, 3, fill=fill, outline=edge)
        self.d.line([(x + 1) * S, (y - 1) * S + 1, (x + 15) * S, (y - 1) * S + 1], fill=alpha(light, 0.55))
        self.hole(x, y)

    def pad(self, i, color):
        x, y = slot_xy(i)
        self.blend_rr(x - 2, y - 2, x + 18, y + 18, 5, alpha(color, 0.16))
        self.slot(i, edge=mix(color, SLOT_EDGE, 0.35), light=color, fill=mix(SLOT, color, 0.07))

    def track(self, i0, i1):
        x0, y0 = slot_xy(i0)
        x1, _ = slot_xy(i1)
        self.rr(x0 - 3, y0 - 3, x1 + 19, y0 + 19, 6, fill=BAR, outline=BAR_EDGE)

    def label(self, text, x, y, color):
        """Крошечная пиксельная подпись 3×5 (только цифры и знаки из DIGITS)."""
        for ch in text:
            rows = DIGITS.get(ch)
            if rows is None:
                x += 3
                continue
            for j, row in enumerate(rows):
                for i, v in enumerate(row):
                    if v == "#":
                        self.d.rectangle([(x + i) * S, (y + j) * S, (x + i) * S + S - 1, (y + j) * S + S - 1], fill=color)
            x += len(rows[0]) + 1


def panel(accent=MELON, accent2=LAMP):
    c = Canvas()
    c.rr(0, 0, W, H + 12, 7, fill=PANEL, outline=BORDER)
    c.glow(88, 0, 120, 34, (255, 236, 220), 0.05)
    c.hline_grad(12, W - 12, 0, accent, accent2, thick=2)
    c.glow(88, 1, 70, 6, accent, 0.12)
    melon_icon(c, 6, 5)
    for x in range(8 * S, (W - 8) * S):
        t = abs((x / S) - 88) / 80
        c.im.putpixel((x, 15 * S + 1), alpha(mix((90, 70, 115), PANEL, t), 1))
    return c


def melon_icon(c, x, y):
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


# ---------------------------------------------------------------- иконки 32×32

def finish(img):
    """Объём как у иконок Esc-меню: блик сверху-слева, тень снизу-справа, тёмный контур."""
    px = img.load()
    out = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    po = out.load()

    def filled(x, y):
        return 0 <= x < N and 0 <= y < N and px[x, y][3] > 0

    def same(x, y, c):
        return filled(x, y) and px[x, y][:3] == c[:3]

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


class Icons:
    """Сборщик иконок: @icons.add("имя") над функцией (d, img) рисует и сохраняет."""

    def __init__(self):
        self.items = {}

    def add(self, name):
        def deco(fn):
            img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
            fn(ImageDraw.Draw(img), img)
            self.items[name] = finish(img)
            return fn
        return deco

    def put(self, name, img):
        self.items[name] = img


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
    gap = 1 if sum(widths) + (len(s) - 1) * 2 > 28 else 2
    total = sum(widths) + (len(s) - 1) * gap
    if total > 30:
        scale = 1
        widths = [len(DIGITS[ch][0]) for ch in s]
        gap = 1
        total = sum(widths) + (len(s) - 1) * gap
        y += 2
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
    label = sign + ("1K" if n == 1000 else str(n))
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    ImageDraw.Draw(img).rounded_rectangle([2, 4, 29, 27], 6, fill=color)
    base = finish(img)
    text_px(base, label, OUTLINE, 12)
    text_px(base, label, WHITE, 11)
    return base


# ---------------------------------------------------------------- общие картинки

def melon_slice(d, x, y, s=1.0, rind=True):
    """Долька арбуза (ломтик) — опорная картинка донат-валюты."""
    def P(px, py):
        return (x + px * s, y + py * s)
    d.pieslice([P(0, -14), P(28, 14)], 0, 180, fill=DGREEN)
    d.pieslice([P(1, -14), P(27, 12)], 0, 180, fill=GREEN)
    d.pieslice([P(3, -14), P(25, 10)], 0, 180, fill=WHITE)
    d.pieslice([P(4, -14), P(24, 9)], 0, 180, fill=MELON)
    for sx, sy in ((9, 3), (14, 5), (19, 3)):
        d.rectangle([P(sx, sy), P(sx + 1, sy + 1)], fill=FLAT(OUTLINE))


def coin(d, x, y, r=8):
    d.ellipse([x - r, y - r, x + r, y + r], fill=GOLD)
    d.ellipse([x - r + 3, y - r + 3, x + r - 3, y + r - 3], fill=COIN)
    d.rectangle([x - 1, y - r + 5, x + 1, y + r - 5], fill=FLAT(DGOLD))


# ---------------------------------------------------------------- сборка пакета

def save_backgrounds(root, font_name, backgrounds):
    """backgrounds: [(имя, Canvas)] → половинки в textures/font/<font>/, шрифт font/<font>.json.

    Символы: U+E000+2k (левая половина) и U+E001+2k (правая); пробелы F000..F003 как у аукциона.
    """
    a = f"{root}/assets/arbuzik"
    os.makedirs(f"{a}/textures/font/{font_name}", exist_ok=True)
    os.makedirs(f"{a}/font", exist_ok=True)
    providers = [{"type": "space", "advances": {"": -1, "": -8, "": -169, "": 13}}]
    half = W * S // 2
    for k, (name, canvas) in enumerate(backgrounds):
        for j, (x0, x1) in enumerate(((0, half), (half, W * S))):
            side = "lr"[j]
            canvas.im.crop((x0, 0, x1, H * S)).save(f"{a}/textures/font/{font_name}/{name}_{side}.png")
            providers.append({"type": "bitmap", "file": f"arbuzik:font/{font_name}/{name}_{side}.png",
                              "height": H, "ascent": ASCENT, "chars": [chr(0xE000 + k * 2 + j)]})
        canvas.im.save(f"/tmp/{font_name}_bg_{name}.png")
    with open(f"{a}/font/{font_name}.json", "w", encoding="utf-8") as f:
        json.dump({"providers": providers}, f, indent=2, ensure_ascii=True)


def save_icons(root, folder, icons):
    a = f"{root}/assets/arbuzik"
    for sub in ("textures/item", "models/item", "items"):
        os.makedirs(f"{a}/{sub}/{folder}", exist_ok=True)
    for name, im in icons.items.items():
        im.save(f"{a}/textures/item/{folder}/{name}.png")
        with open(f"{a}/models/item/{folder}/{name}.json", "w") as f:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"arbuzik:item/{folder}/{name}"}}, f, indent=2)
        with open(f"{a}/items/{folder}/{name}.json", "w") as f:
            json.dump({"model": {"type": "minecraft:model", "model": f"arbuzik:item/{folder}/{name}"}}, f, indent=2)
    cols = 12
    sheet = Image.new("RGBA", (cols * 72, ((len(icons.items) + cols - 1) // cols) * 72), PANEL)
    for k, (n, im) in enumerate(icons.items.items()):
        sheet.alpha_composite(im.resize((64, 64), Image.NEAREST), ((k % cols) * 72 + 4, (k // cols) * 72 + 4))
    sheet.save(f"/tmp/{folder}_icons.png")


def save_pack(root, description, icon):
    with open(f"{root}/pack.mcmeta", "w", encoding="utf-8") as f:
        json.dump({"pack": {"description": description, "pack_format": 75, "min_format": 75, "max_format": 75}},
                  f, indent=2, ensure_ascii=False)
    icon.resize((128, 128), Image.NEAREST).save(f"{root}/pack.png")


def copy_to_mod(root, mod_resources, paths):
    """Копирует в ресурсы мода ТОЛЬКО свои файлы (paths — относительно assets/arbuzik), чужие не трогает."""
    src = f"{root}/assets/arbuzik"
    dst = os.path.join(mod_resources, "assets/arbuzik")
    for rel in paths:
        s, d = os.path.join(src, rel), os.path.join(dst, rel)
        if os.path.isdir(s):
            if os.path.isdir(d):
                shutil.rmtree(d)
            shutil.copytree(s, d)
        else:
            os.makedirs(os.path.dirname(d), exist_ok=True)
            shutil.copy2(s, d)
    print("скопировано в", dst)
