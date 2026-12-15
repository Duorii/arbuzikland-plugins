"""Рисует ресурсы меню привилегий: фоны окон (шрифт arbuzik:ranks) и кнопки ranks/*.

Запуск из ArbuzikLand_Ranks/:  python3 tools/gen_art.py [путь к client-mod/src/main/resources]
Значки рангов: Крестьянин — росток, Воин — меч, Рыцарь — щит, Колдун — кристалл (id scroll), Чародей — руна.
Значки — пиксельные 9×9 из pixel_emblems.py (читаются в чате при любом масштабе).
"""
import json
import math
import os
import shutil
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "tools"))
from arbuz_art import *  # noqa: E402,F401,F403
from pixel_emblems import SPRITES, SIZE as PX, SCALE as PXS, sprite  # noqa: E402

ROOT = "resourcepack"

# цвета рангов (как в config.yml)
SPROUT_C = (155, 215, 122, 255)
SWORD_C = (127, 200, 255, 255)
SHIELD_C = (255, 196, 107, 255)
SCROLL_C = (192, 140, 255, 255)
RUNE_C = (255, 90, 110, 255)
RANK_COLORS = [SPROUT_C, SWORD_C, SHIELD_C, SCROLL_C, RUNE_C]


# ---------------------------------------------------------------- фоны

def bg_ranks():
    c = panel(MELON, PLUM)
    # пьедесталы под пятью рангами: подсветка цветом ранга и ступенька, растущая к Чародею
    for k, col in enumerate(RANK_COLORS):
        i = 11 + k
        x, y = slot_xy(i)
        h = 2 + k * 2
        c.rr(x + 1, y + 19, x + 15, y + 20 + h, 2, fill=mix(BAR, col, 0.35), outline=mix(BAR_EDGE, col, 0.6))
        c.slot(i, edge=col, light=CREAM, fill=mix(SLOT, col, 0.12))
    c.rr(22, 70, W - 22, 108, 6, fill=BAR, outline=BAR_EDGE)
    for i, col in {29: CREAM, 31: RIND, 33: LAMP, 38: PLUM, 40: LAMP, 42: SKY}.items():
        c.pad(i, col)
    c.pad(49, BAD)
    return c


def bg_colors():
    c = panel(MELON, PLUM)
    c.slot(4, edge=LAMP, light=CREAM, fill=mix(SLOT, LAMP, 0.05), big=True)
    c.rr(31, 51, W - 31, 89, 6, fill=BAR, outline=BAR_EDGE)
    swatch = [MELON, RIND, LAMP, SKY, PLUM, CREAM, (255, 150, 90, 255), (110, 220, 200, 255)]
    for k, i in enumerate((20, 21, 22, 23, 24, 29, 30, 31, 32, 33)):
        c.pad(i, swatch[k % len(swatch)])
    c.pad(40, CREAM)
    c.pad(45, RIND)
    return c


# ---------------------------------------------------------------- кнопки

icons = Icons()


@icons.add("emblem_sprout")
def _(d, img):
    # горшочек с ростком
    d.polygon([(8, 20), (24, 20), (22, 30), (10, 30)], fill=(196, 110, 70, 255))
    d.rectangle([7, 19, 25, 22], fill=(220, 130, 85, 255))
    d.rectangle([15, 8, 16, 20], fill=GREEN)
    d.ellipse([4, 6, 16, 14], fill=GREEN)
    d.ellipse([15, 2, 28, 11], fill=SPROUT_C)
    d.line([7, 10, 14, 10], fill=FLAT(DGREEN))
    d.line([18, 6, 26, 6], fill=FLAT(DGREEN))


@icons.add("emblem_sword")
def _(d, img):
    # клинок по диагонали
    d.polygon([(27, 2), (30, 2), (30, 5), (13, 22), (10, 19)], fill=STEEL)
    d.line([28, 4, 12, 20], fill=FLAT(WHITE))
    # гарда
    d.polygon([(6, 17), (9, 14), (18, 23), (15, 26)], fill=SWORD_C)
    # рукоять и навершие
    d.polygon([(10, 22), (12, 24), (6, 30), (4, 28)], fill=BROWN)
    d.ellipse([1, 27, 6, 32], fill=GOLD)


@icons.add("emblem_shield")
def _(d, img):
    d.polygon([(4, 4), (16, 1), (28, 4), (27, 17), (16, 30), (5, 17)], fill=SHIELD_C)
    d.polygon([(8, 7), (16, 5), (24, 7), (23, 16), (16, 25), (9, 16)], fill=(210, 120, 60, 255))
    # арбузная долька на щите
    d.pieslice([10, 4, 22, 18], 0, 180, fill=GREEN)
    d.pieslice([11, 4, 21, 16], 0, 180, fill=WHITE)
    d.pieslice([12, 4, 20, 15], 0, 180, fill=MELON)
    d.rectangle([10, 4, 22, 10], fill=(210, 120, 60, 255))
    d.point([(14, 12), (17, 13)], fill=FLAT(OUTLINE))


@icons.add("emblem_scroll")
def _(d, img):
    d.rectangle([6, 6, 26, 26], fill=PAPER)
    d.ellipse([2, 3, 10, 10], fill=DPAPER)
    d.ellipse([22, 22, 30, 29], fill=DPAPER)
    d.rectangle([6, 3, 26, 7], fill=DPAPER)
    d.rectangle([6, 25, 26, 29], fill=DPAPER)
    for y in (11, 15, 19):
        d.line([10, y, 22, y], fill=FLAT(SCROLL_C))
    d.ellipse([18, 18, 25, 25], fill=MELON)


@icons.add("emblem_rune")
def _(d, img):
    # рунный камень с сияющим знаком
    d.polygon([(6, 30), (5, 10), (10, 3), (22, 2), (27, 8), (26, 30)], fill=(90, 80, 115, 255))
    d.polygon([(8, 28), (8, 11), (12, 6), (20, 5), (24, 10), (23, 28)], fill=(112, 100, 140, 255))
    rune = [(16, 8), (16, 25)]
    d.line(rune, fill=FLAT(RUNE_C), width=2)
    d.line([(16, 12), (21, 16)], fill=FLAT(RUNE_C), width=2)
    d.line([(16, 12), (11, 16)], fill=FLAT(RUNE_C), width=2)
    d.line([(16, 19), (20, 23)], fill=FLAT(RUNE_C), width=2)
    d.point([(27, 2), (29, 5), (3, 6)], fill=FLAT(LAMP))


# ---- роли: персонал и медиа (значки в чате и TAB, U+E015..E01A) ----

@icons.add("emblem_youtube")
def _(d, img):
    # красная плашка с белым треугольником «смотреть»
    d.rounded_rectangle([1, 6, 30, 26], 7, fill=(235, 45, 45, 255))
    d.rounded_rectangle([1, 6, 30, 12], 6, fill=(255, 90, 90, 255))
    d.rectangle([3, 11, 28, 13], fill=(235, 45, 45, 255))
    d.polygon([(12, 10), (12, 22), (22, 16)], fill=WHITE)


@icons.add("emblem_tiktok")
def _(d, img):
    # нота с голубой и розовой «тенями»
    def note(dx, dy, col):
        d.rectangle([16 + dx, 3 + dy, 19 + dx, 22 + dy], fill=col)
        d.ellipse([7 + dx, 18 + dy, 19 + dx, 29 + dy], fill=col)
        d.polygon([(19 + dx, 3 + dy), (28 + dx, 8 + dy), (28 + dx, 12 + dy), (19 + dx, 8 + dy)], fill=col)
    d.rounded_rectangle([1, 1, 30, 30], 7, fill=(24, 22, 30, 255))
    note(-2, -1, (37, 244, 238, 255))
    note(2, 1, (254, 44, 85, 255))
    note(0, 0, WHITE)
    d.ellipse([10, 20, 16, 26], fill=(24, 22, 30, 255))


@icons.add("emblem_twitch")
def _(d, img):
    # фиолетовое облачко-экран с двумя «глазками»
    d.polygon([(4, 2), (29, 2), (29, 20), (22, 27), (16, 27), (11, 31), (11, 27), (4, 27)], fill=(145, 70, 255, 255))
    d.polygon([(8, 6), (25, 6), (25, 18), (20, 23), (8, 23)], fill=WHITE)
    d.rectangle([13, 10, 15, 17], fill=(145, 70, 255, 255))
    d.rectangle([19, 10, 21, 17], fill=(145, 70, 255, 255))


@icons.add("emblem_admin")
def _(d, img):
    # корона с рубинами
    d.polygon([(3, 25), (3, 9), (10, 16), (16, 5), (22, 16), (29, 9), (29, 25)], fill=GOLD)
    d.rectangle([3, 23, 29, 28], fill=DGOLD)
    d.line([(4, 22), (28, 22)], fill=FLAT((255, 230, 140, 255)))
    for x in (8, 16, 24):
        d.ellipse([x - 3, 15, x + 3, 21], fill=(255, 60, 90, 255))
        d.point([(x - 1, 16)], fill=FLAT(WHITE))
    for x, y in ((3, 8), (16, 4), (29, 8)):
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=(255, 230, 140, 255))


@icons.add("emblem_moder")
def _(d, img):
    # молоток судьи
    d.polygon([(4, 27), (7, 30), (20, 17), (17, 14)], fill=BROWN)
    d.line([(6, 28), (18, 16)], fill=FLAT((190, 125, 70, 255)))
    d.polygon([(12, 9), (21, 0), (31, 10), (22, 19)], fill=(255, 183, 3, 255))
    d.polygon([(15, 9), (21, 3), (28, 10), (22, 16)], fill=(255, 214, 90, 255))
    d.line([(12, 9), (22, 19)], fill=FLAT(DGOLD), width=2)
    d.line([(21, 0), (31, 10)], fill=FLAT(DGOLD), width=2)


@icons.add("emblem_helper")
def _(d, img):
    # спасательный круг
    d.ellipse([2, 2, 30, 30], fill=WHITE)
    blue = (60, 150, 230, 255)
    for a in (45, 135, 225, 315):
        d.pieslice([2, 2, 30, 30], a - 22, a + 22, fill=blue)
    d.ellipse([10, 10, 22, 22], fill=(0, 0, 0, 0))
    d.arc([9, 9, 23, 23], 0, 360, fill=FLAT((40, 90, 160, 255)))


@icons.add("my_rank")
def _(d, img):
    d.ellipse([10, 3, 22, 15], fill=(240, 196, 160, 255))
    d.rounded_rectangle([5, 16, 27, 31], 6, fill=MELON)
    d.polygon([(9, 6), (9, 0), (12, 3), (16, 0), (20, 3), (23, 0), (23, 6)], fill=GOLD)
    d.point([(13, 9), (18, 9)], fill=FLAT(OUTLINE))


@icons.add("shop")
def _(d, img):
    d.polygon([(2, 6), (7, 6), (10, 20), (26, 20), (29, 9), (9, 9)], fill=RIND)
    d.rectangle([9, 9, 28, 12], fill=FLAT(shade(RIND, 0.3)))
    d.ellipse([9, 22, 15, 28], fill=STEEL)
    d.ellipse([21, 22, 27, 28], fill=STEEL)
    melon_slice(d, 12, 0, 0.5)


@icons.add("case")
def _(d, img):
    d.rectangle([3, 12, 28, 29], fill=(120, 80, 160, 255))
    d.rectangle([3, 8, 28, 14], fill=(150, 105, 200, 255))
    d.rectangle([14, 8, 17, 29], fill=GOLD)
    d.rectangle([12, 13, 19, 18], fill=COIN)
    d.polygon([(9, 7), (15, 1), (15, 7)], fill=MELON)
    d.polygon([(22, 7), (16, 1), (16, 7)], fill=MELON)


@icons.add("palette")
def _(d, img):
    d.ellipse([2, 4, 29, 28], fill=PAPER)
    d.ellipse([17, 17, 23, 23], fill=(0, 0, 0, 0))
    for (x, y), col in zip(((8, 9), (15, 6), (22, 9), (7, 17)), (MELON, LAMP, RIND, SKY)):
        d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=FLAT(col))


@icons.add("palette_off")
def _(d, img):
    d.ellipse([2, 4, 29, 28], fill=GRAY)
    d.ellipse([17, 17, 23, 23], fill=(0, 0, 0, 0))
    for x, y in ((8, 9), (15, 6), (22, 9), (7, 17)):
        d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=FLAT(LGRAY))


def gift_box(d, box, ribbon):
    d.rectangle([4, 13, 27, 29], fill=box)
    d.rectangle([2, 9, 29, 14], fill=shade(box, 0.15))
    d.rectangle([14, 9, 17, 29], fill=ribbon)
    d.ellipse([7, 2, 15, 10], fill=ribbon)
    d.ellipse([16, 2, 24, 10], fill=ribbon)
    d.ellipse([10, 5, 13, 8], fill=(0, 0, 0, 0))
    d.ellipse([18, 5, 21, 8], fill=(0, 0, 0, 0))


@icons.add("gift")
def _(d, img):
    gift_box(d, SWORD_C, MELON)


@icons.add("gift_off")
def _(d, img):
    gift_box(d, GRAY, LGRAY)


@icons.add("reset")
def _(d, img):
    d.arc([5, 5, 27, 27], 40, 330, fill=CREAM, width=4)
    d.polygon([(22, 2), (30, 9), (21, 12)], fill=CREAM)


SWATCHES = {
    "melon": [(255, 90, 110)], "rind": [(95, 208, 138)], "lamp": [(255, 196, 107)], "sky": [(127, 200, 255)],
    "plum": [(192, 140, 255)], "cream": [(255, 241, 226)],
    "sunset": [(255, 90, 110), (255, 196, 107)], "mint": [(95, 208, 138), (127, 200, 255)],
}


def swatch(cols):
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # капля краски
    d.ellipse([5, 9, 27, 31], fill=cols[0] + (255,))
    d.polygon([(16, 1), (7, 15), (25, 15)], fill=cols[0] + (255,))
    if len(cols) > 1:
        px = img.load()
        for y in range(N):
            t = y / (N - 1)
            c = mix(cols[0] + (255,), cols[1] + (255,), t)
            for x in range(N):
                if px[x, y][3]:
                    px[x, y] = c
    out = finish(img)
    ImageDraw.Draw(out).ellipse([10, 16, 14, 20], fill=(255, 255, 255, 200))
    return out


for k, cols in SWATCHES.items():
    icons.put(f"swatch_{k}", swatch(cols))


def add_chat_glyphs():
    """Значки рангов для чата и TAB в том же шрифте arbuzik:ranks: U+E010..E01A (ранги, затем роли), высотой строчной буквы.
    Картинки — пиксельные значки 9×9 (×4), один пиксель значка = один пиксель строки."""
    path = f"{ROOT}/assets/arbuzik/font/ranks.json"
    data = json.load(open(path, encoding="utf-8"))
    for k, glyph in enumerate(("sprout", "sword", "shield", "scroll", "rune",
                               "youtube", "tiktok", "twitch", "admin", "moder", "helper")):
        data["providers"].append({"type": "bitmap", "file": f"arbuzik:item/ranks/emblem_{glyph}.png",
                                  "height": PX, "ascent": PX - 2, "chars": [chr(0xE010 + k)]})
    json.dump(data, open(path, "w", encoding="utf-8"), indent=2, ensure_ascii=True)


# ---- плашки для чата, ника над головой, TAB и профиля (U+E020..E02A) ----
# Высота 9 px строки, картинка в 4 раза детальнее (36 px). Ранги и медиа: крупный пиксельный
# значок слева + плашка с названием. Персонал (Админ, Модер, Хелпер): только плашка с фоном
# и названием (просьба юзера). Ширина ≤ 256 — шире атлас шрифта не рисует.
BADGES = [  # (значок, название, цвет)
    ("sprout", "КРЕСТЬЯНИН", SPROUT_C), ("sword", "ВОИН", SWORD_C), ("shield", "РЫЦАРЬ", SHIELD_C),
    ("scroll", "КОЛДУН", SCROLL_C), ("rune", "ЧАРОДЕЙ", RUNE_C),
    ("youtube", "ЮТУБ", (255, 59, 59, 255)), ("tiktok", "ТИК-ТОК", (37, 244, 238, 255)),
    ("twitch", "ТВИЧ", (169, 112, 255, 255)), ("admin", "АДМИН", (255, 77, 109, 255)),
    ("moder", "МОДЕР", (255, 183, 3, 255)), ("helper", "ХЕЛПЕР", (142, 202, 230, 255)),
]
STAFF = {"admin", "moder", "helper"}
BADGE_FONT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..", "arbuzikland_launcher",
                          "client-mod", "src", "main", "resources", "assets", "arbuzik-client", "font", "unbounded-cyrillic.ttf")


def badge(glyph, title, col):
    from PIL import ImageFont
    font_path = os.environ.get("ARBUZIK_BADGE_FONT", BADGE_FONT)
    f = ImageFont.truetype(font_path, 18)
    # в кириллическом подмножестве нет дефиса — берём его из латинского
    fl = ImageFont.truetype(font_path.replace("cyrillic", "latin"), 18)
    parts = [(ch, fl if ch in "-" else f) for ch in title]
    tw = sum(ff.getlength(ch) for ch, ff in parts)
    H = PX * PXS
    staff = glyph in STAFF
    x0 = 0 if staff else H - 10          # плашка начинается под правым краем значка
    W = min(256, int(x0 + (12 if staff else 16) + tw + 12))
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    dark = (24, 18, 32, 255)
    top, bot = mix(dark, col, 0.78), mix(dark, col, 0.50)
    # тело: тёмный контур, светлый кант, вертикальный градиент цвета роли, блик сверху
    d.rounded_rectangle([x0, 2, W - 1, H - 3], 10, fill=dark)
    d.rounded_rectangle([x0 + 2, 4, W - 3, H - 5], 8, fill=mix(col, (255, 255, 255, 255), 0.35))
    body = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    bd = ImageDraw.Draw(body)
    for y in range(H):
        bd.line([(0, y), (W, y)], fill=mix(top, bot, y / (H - 1)))
    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).rounded_rectangle([x0 + 4, 6, W - 5, H - 7], 6, fill=255)
    img.paste(body, (0, 0), mask)
    d.rounded_rectangle([x0 + 8, 8, W - 9, 10], 1, fill=alpha((255, 255, 255, 255), 0.22))
    # название с тёмной тенью — белое, жирное
    x, y = x0 + (12 if staff else 16), (H - 22) // 2
    for ch, ff in parts:
        for dx, dy in ((2, 2), (1, 2), (2, 1)):
            d.text((x + dx, y + dy), ch, font=ff, fill=(14, 8, 20, 230))
        d.text((x, y), ch, font=ff, fill=(255, 252, 246, 255))
        x += ff.getlength(ch)
    if not staff:
        img.alpha_composite(sprite(glyph), (0, 0))
    return img


def add_badges():
    path = f"{ROOT}/assets/arbuzik/font/ranks.json"
    data = json.load(open(path, encoding="utf-8"))
    out = f"{ROOT}/assets/arbuzik/textures/font/ranks"
    os.makedirs(out, exist_ok=True)
    for k, (glyph, title, col) in enumerate(BADGES):
        badge(glyph, title, col).save(f"{out}/badge_{glyph}.png")
        data["providers"].append({"type": "bitmap", "file": f"arbuzik:font/ranks/badge_{glyph}.png",
                                  "height": PX, "ascent": PX - 2, "chars": [chr(0xE020 + k)]})
    json.dump(data, open(path, "w", encoding="utf-8"), indent=2, ensure_ascii=True)


# значки в меню и в чате — те же пиксельные, что в плашках
for _g in SPRITES:
    icons.put("emblem_" + _g, sprite(_g))


if __name__ == "__main__":
    if os.path.isdir(ROOT):
        shutil.rmtree(ROOT)
    save_backgrounds(ROOT, "ranks", [("ranks", bg_ranks()), ("colors", bg_colors())])
    save_icons(ROOT, "ranks", icons)
    add_chat_glyphs()
    add_badges()
    save_pack(ROOT, "Arbuzik Land — привилегии", icons.items["emblem_rune"])
    if len(sys.argv) > 1:
        copy_to_mod(ROOT, sys.argv[1], ["font/ranks.json", "textures/font/ranks", "textures/item/ranks",
                                         "models/item/ranks", "items/ranks"])
    print(len(icons.items), "кнопок, фоны: ranks/colors")
