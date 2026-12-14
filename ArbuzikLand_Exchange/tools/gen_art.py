"""Рисует ресурсы биржи ломтиков: фоны окон (шрифт arbuzik:exchange) и кнопки exchange/*.

Запуск из ArbuzikLand_Exchange/:  python3 tools/gen_art.py [путь к client-mod/src/main/resources]
Результат: resourcepack/ и, если указан путь, копия своих файлов в ресурсы мода (чужие не трогаются).
Общие кнопки (стрелки, сортировка, «подтвердить»…) берутся из рисунков аукциона (auction/*).
"""
import os
import shutil
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "tools"))
from arbuz_art import *  # noqa: E402,F401,F403

ROOT = "resourcepack"


# ---------------------------------------------------------------- фоны

def bg_grid():
    c = panel(LAMP, MELON)
    for i in range(45):
        c.slot(i)
    c.rr(4, 104, W - 4, 126, 6, fill=BAR, outline=BAR_EDGE)
    colors = {45: RIND, 46: LAMP, 47: LAMP, 48: MELON, 49: RIND, 50: RIND, 51: LAMP, 52: COIN, 53: RIND}
    for i, col in colors.items():
        c.pad(i, col)
    return c


def bg_deal():
    c = panel(LAMP, MELON)
    c.slot(13, edge=MELON, light=CREAM, fill=mix(SLOT, MELON, 0.05), big=True)
    c.track(28, 34)
    for i in (28, 29, 30):
        c.pad(i, BAD)
    for i in (32, 33, 34):
        c.pad(i, RIND)
    c.pad(31, COIN)
    c.pad(38, LAMP)
    c.slot(40, edge=RIND, light=CREAM, fill=mix(SLOT, RIND, 0.08), big=True)
    c.pad(42, BAD)
    c.pad(49, COIN)
    return c


def bg_create():
    c = panel(LAMP, MELON)
    c.slot(11, edge=MELON, light=CREAM, fill=mix(SLOT, MELON, 0.06), big=True)
    c.slot(13, edge=LAMP, light=CREAM, fill=mix(SLOT, LAMP, 0.05), big=True)
    c.slot(15, edge=COIN, light=CREAM, fill=mix(SLOT, COIN, 0.06), big=True)
    # стрелки «↔» между видами заявки
    for x0 in (49, 113):
        c.rr(x0, 30, x0 + 14, 32, 1, fill=alpha(LAMP, 0.55))
    # подписи рядов
    c.track(27, 35)
    for i in (27, 28, 29, 30):
        c.pad(i, BAD)
    for i in (32, 33, 34, 35):
        c.pad(i, RIND)
    c.pad(31, COIN)
    c.track(37, 44)
    for i in (37, 38, 39):
        c.pad(i, BAD)
    for i in (41, 42, 43):
        c.pad(i, RIND)
    c.pad(40, MELON)
    c.pad(44, LAMP)
    c.pad(45, RIND)
    c.slot(49, edge=RIND, light=CREAM, fill=mix(SLOT, RIND, 0.08), big=True)
    c.pad(53, PLUM)
    return c


# ---------------------------------------------------------------- кнопки

icons = Icons()


@icons.add("order_sell")
def _(d, img):
    melon_slice(d, 2, 6)
    # ценник
    d.polygon([(18, 18), (24, 13), (31, 13), (31, 25), (24, 25)], fill=LAMP)
    d.ellipse([25, 17, 27, 19], fill=(0, 0, 0, 0))


@icons.add("order_buy")
def _(d, img):
    # мешочек монет
    d.ellipse([3, 10, 25, 31], fill=BROWN)
    d.polygon([(8, 4), (20, 4), (17, 11), (11, 11)], fill=BROWN)
    d.rectangle([9, 10, 19, 12], fill=FLAT(DBROWN))
    coin(d, 14, 21, 6)
    melon_slice(d, 17, 1, 0.5)


@icons.add("create")
def _(d, img):
    d.rounded_rectangle([4, 3, 24, 29], 2, fill=PAPER)
    for y in (8, 12, 16, 20):
        d.line([8, y, 20, y], fill=FLAT(DPAPER))
    d.ellipse([16, 16, 31, 31], fill=GREEN)
    d.rectangle([22, 19, 25, 28], fill=FLAT(WHITE))
    d.rectangle([19, 22, 28, 25], fill=FLAT(WHITE))


@icons.add("rate")
def _(d, img):
    d.rounded_rectangle([2, 3, 29, 28], 3, fill=(52, 42, 70, 255))
    pts = [(5, 23), (11, 17), (15, 20), (21, 11), (26, 7)]
    d.line(pts, fill=FLAT(RIND), width=2)
    d.polygon([(22, 6), (28, 5), (27, 11)], fill=FLAT(RIND))
    d.line([5, 25, 27, 25], fill=FLAT(LGRAY))


def arrow_right(d, y, color):
    d.polygon([(12, y - 3), (19, y - 3), (19, y - 6), (24, y), (19, y + 6), (19, y + 3), (12, y + 3)], fill=color)


@icons.add("type_sell")
def _(d, img):
    melon_slice(d, 0, 2, 0.5)
    arrow_right(d, 16, LAMP)
    coin(d, 25, 22, 6)


@icons.add("type_buy")
def _(d, img):
    coin(d, 7, 9, 6)
    arrow_right(d, 16, LAMP)
    melon_slice(d, 16, 16, 0.5)


@icons.add("amount")
def _(d, img):
    melon_slice(d, 3, 14, 0.85)
    melon_slice(d, 3, 9, 0.85)
    melon_slice(d, 3, 4, 0.85)


@icons.add("price")
def _(d, img):
    coin(d, 14, 17, 12)
    d.polygon([(20, 2), (26, 2), (30, 6), (30, 12), (24, 12), (20, 8)], fill=LAMP)


@icons.add("wallet")
def _(d, img):
    d.rounded_rectangle([2, 9, 27, 28], 3, fill=BROWN)
    d.rounded_rectangle([18, 15, 30, 23], 2, fill=DBROWN)
    d.ellipse([21, 17, 25, 21], fill=GOLD)
    melon_slice(d, 3, 0, 0.55)
    coin(d, 21, 6, 5)


for n in (1, 10, 64, 100, 1000):
    icons.put(f"plus_{n}", step_icon("+", n, GREEN))
    icons.put(f"minus_{n}", step_icon("-", n, RED))


if __name__ == "__main__":
    if os.path.isdir(ROOT):
        shutil.rmtree(ROOT)
    save_backgrounds(ROOT, "exchange", [("grid", bg_grid()), ("deal", bg_deal()), ("create", bg_create())])
    save_icons(ROOT, "exchange", icons)
    save_pack(ROOT, "Arbuzik Land — биржа ломтиков", icons.items["order_sell"])
    if len(sys.argv) > 1:
        copy_to_mod(ROOT, sys.argv[1], ["font/exchange.json", "textures/font/exchange", "textures/item/exchange",
                                         "models/item/exchange", "items/exchange"])
    print(len(icons.items), "кнопок, фоны: grid/deal/create")
