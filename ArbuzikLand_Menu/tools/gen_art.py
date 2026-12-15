"""Рисует ресурсы меню навигации /menu: фон окна (шрифт arbuzik:menu) и кнопки menu/*.

Запуск из ArbuzikLand_Menu/:  python3 tools/gen_art.py [путь к client-mod/src/main/resources]
Результат: resourcepack/ и, если указан путь, копия СВОИХ файлов (menu*) в ресурсы мода.
Ячейки фонов совпадают с config.yml по умолчанию:
  главное  — профиль 4; разделы 20 22 24 / 29 31 33 / 38 40 42; закрыть 49
"""
import os
import shutil
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "tools"))
from arbuz_art import *  # noqa: E402,F401,F403

ROOT = "resourcepack"
PINK = (255, 122, 140, 255)
ORANGE = (255, 138, 91, 255)
SPROUT = (155, 215, 122, 255)
EMERALD = (60, 210, 120, 255)
DEMERALD = (25, 140, 80, 255)
STONE = (140, 135, 150, 255)
DSTONE = (100, 96, 112, 255)
WATER = (90, 160, 230, 255)
NETHER = (170, 50, 60, 255)
ENDC = (40, 30, 60, 255)

MAIN = {20: LAMP, 22: PINK, 24: SKY, 29: RIND, 31: BAD, 33: PLUM, 38: MELON, 40: RIND, 42: MELON}


# ---------------------------------------------------------------- фоны

def rows_bar(c, first_row, last_row):
    """Мягкая подложка под сеткой кнопок 3×3."""
    _, y0 = slot_xy(first_row * 9)
    _, y1 = slot_xy(last_row * 9)
    x0, _ = slot_xy(20)
    x1, _ = slot_xy(24)
    c.rr(x0 - 14, y0 - 5, x1 + 30, y1 + 21, 7, fill=mix(PANEL, BAR, 0.65), outline=mix(BAR_EDGE, PANEL, 0.35))


def ribbon(c, y, x0, x1, c0, c1):
    for x in range(x0 * S, x1 * S):
        t = (x - x0 * S) / max(1, (x1 - x0) * S - 1)
        c.im.putpixel((x, y * S), mix(c0, c1, t))
        c.im.putpixel((x, y * S + 1), alpha(mix(c0, c1, t), 0.45))


def seed(c, x, y, col=OUTLINE):
    c.d.rectangle([x * S, y * S, x * S + 1, y * S + 2], fill=col)


def profile_slot(c, i, color):
    x, y = slot_xy(i)
    c.glow(x + 8, y + 8, 30, 14, color, 0.10)
    ribbon(c, y + 8, 16, x - 6, PANEL, color)
    ribbon(c, y + 8, x + 22, W - 16, color, PANEL)
    for sx in (24, 34, W - 37, W - 27):
        seed(c, sx, y + 5, mix(color, PANEL, 0.4))
    c.slot(i, edge=color, light=CREAM, fill=mix(SLOT, color, 0.10), big=True)


def bg_main():
    c = panel(MELON, LAMP)
    profile_slot(c, 4, LAMP)
    rows_bar(c, 2, 4)
    for i, col in MAIN.items():
        c.pad(i, col)
    c.pad(49, BAD)
    return c


# ---------------------------------------------------------------- кнопки

icons = Icons()


@icons.add("auction")
def _(d, img):
    # молоток аукциониста и подставка
    d.rounded_rectangle([2, 25, 17, 30], 2, fill=DBROWN)
    d.rectangle([4, 23, 15, 25], fill=BROWN)
    d.line([(14, 12), (28, 26)], fill=BROWN, width=4)
    d.polygon([(4, 10), (12, 2), (21, 11), (13, 19)], fill=GOLD)
    d.line([(7, 13), (15, 5)], fill=FLAT(DGOLD), width=2)
    d.line([(10, 16), (18, 8)], fill=FLAT(DGOLD), width=1)


@icons.add("exchange")
def _(d, img):
    melon_slice(d, 1, 6, 0.55)
    coin(d, 23, 23, 7)
    d.polygon([(19, 4), (27, 4), (27, 1), (31, 6), (27, 11), (27, 8), (19, 8)], fill=RIND)
    d.polygon([(13, 24), (5, 24), (5, 27), (1, 22), (5, 17), (5, 20), (13, 20)], fill=PINK)


@icons.add("fishing")
def _(d, img):
    d.line([(4, 28), (22, 3)], fill=BROWN, width=2)
    d.line([(22, 3), (27, 14)], fill=FLAT(WHITE))
    d.ellipse([14, 15, 28, 25], fill=SKY)
    d.polygon([(14, 20), (8, 15), (8, 25)], fill=WATER)
    d.point([(24, 18)], fill=FLAT(OUTLINE))
    d.rectangle([3, 26, 7, 30], fill=DBROWN)


@icons.add("claim")
def _(d, img):
    # блок изумрудной руды с крышей-флажком
    d.rectangle([5, 11, 27, 30], fill=STONE)
    for x, y in ((8, 14), (18, 13), (12, 21), (21, 23), (8, 26)):
        d.rectangle([x, y, x + 3, y + 3], fill=EMERALD)
    d.rectangle([15, 2, 16, 11], fill=CREAM)
    d.polygon([(17, 2), (25, 4), (17, 7)], fill=MELON)


@icons.add("pvp")
def _(d, img):
    for flip in (False, True):
        pts = [(25, 3), (29, 3), (29, 7), (11, 25), (7, 21)]
        if flip:
            pts = [(31 - x, y) for x, y in pts]
        d.polygon(pts, fill=STEEL)
    d.polygon([(3, 21), (7, 17), (14, 24), (10, 28)], fill=BAD)
    d.polygon([(28, 21), (24, 17), (17, 24), (21, 28)], fill=SKY)
    d.ellipse([1, 26, 6, 31], fill=GOLD)
    d.ellipse([25, 26, 30, 31], fill=GOLD)


@icons.add("donate")
def _(d, img):
    # корона с арбузным камнем
    d.polygon([(3, 10), (9, 17), (16, 5), (23, 17), (29, 10), (27, 26), (5, 26)], fill=GOLD)
    d.rectangle([5, 24, 27, 28], fill=DGOLD)
    d.ellipse([12, 14, 20, 22], fill=MELON)
    d.ellipse([4, 17, 8, 21], fill=PLUM)
    d.ellipse([24, 17, 28, 21], fill=SKY)


@icons.add("friends")
def _(d, img):
    for x, col in ((4, SKY), (17, PINK)):
        d.ellipse([x + 1, 5, x + 10, 14], fill=(240, 196, 160, 255))
        d.rounded_rectangle([x - 1, 15, x + 12, 29], 4, fill=col)
    d.polygon([(16, 6), (13, 3), (11, 5), (16, 10), (21, 5), (19, 3)], fill=MELON)


@icons.add("spawn")
def _(d, img):
    # домик-арбуз
    d.polygon([(16, 3), (30, 15), (2, 15)], fill=GREEN)
    d.polygon([(16, 6), (26, 15), (6, 15)], fill=RIND)
    d.rectangle([5, 15, 27, 29], fill=MELON)
    d.rectangle([5, 15, 27, 17], fill=WHITE)
    d.rectangle([13, 21, 19, 29], fill=DBROWN)
    for x, y in ((8, 20), (23, 21), (9, 26)):
        d.rectangle([x, y, x + 1, y + 2], fill=FLAT(OUTLINE))


@icons.add("site")
def _(d, img):
    # монитор с долькой арбуза
    d.rounded_rectangle([2, 4, 29, 23], 3, fill=GRAY)
    d.rectangle([5, 7, 26, 20], fill=(44, 34, 60, 255))
    melon_slice(d, 8, 10, 0.55)
    d.rectangle([13, 23, 18, 27], fill=DSTEEL)
    d.rectangle([8, 27, 23, 29], fill=LGRAY)


@icons.add("close")
def _(d, img):
    d.line([(7, 7), (24, 24)], fill=BAD, width=5)
    d.line([(24, 7), (7, 24)], fill=BAD, width=5)


@icons.add("soon")
def _(d, img):
    # песочные часы
    d.rectangle([7, 3, 25, 6], fill=BROWN)
    d.rectangle([7, 26, 25, 29], fill=BROWN)
    d.polygon([(9, 6), (23, 6), (17, 16), (23, 26), (9, 26), (15, 16)], fill=(200, 220, 235, 255))
    d.polygon([(11, 8), (21, 8), (16, 14)], fill=LAMP)
    d.polygon([(16, 19), (21, 25), (11, 25)], fill=LAMP)


if __name__ == "__main__":
    if os.path.isdir(ROOT):
        shutil.rmtree(ROOT)
    save_backgrounds(ROOT, "menu", [("main", bg_main())])
    save_icons(ROOT, "menu", icons)
    save_pack(ROOT, "Arbuzik Land — меню навигации", icons.items["spawn"])
    if len(sys.argv) > 1:
        copy_to_mod(ROOT, sys.argv[1], ["font/menu.json", "textures/font/menu", "textures/item/menu",
                                         "models/item/menu", "items/menu"])
    print(len(icons.items), "кнопок, фон: main")
