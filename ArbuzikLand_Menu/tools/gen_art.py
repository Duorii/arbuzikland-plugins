"""Рисует ресурсы меню навигации /menu: фоны окон (шрифт arbuzik:menu) и кнопки menu/*.

Запуск из ArbuzikLand_Menu/:  python3 tools/gen_art.py [путь к client-mod/src/main/resources]
Результат: resourcepack/ и, если указан путь, копия СВОИХ файлов (menu*) в ресурсы мода.
Ячейки фонов совпадают с config.yml по умолчанию:
  главное  — профиль 4; разделы 19 21 23 25 / 29 31 33 / 37 39 41 43; закрыть 49
  варпы    — 20 22 24 / 29 31 33 / 38 40 42; назад 49
  стат-ка  — профиль 4; плитки 19 21 23 25 / 37 39 41 43; назад 49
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

MAIN = {19: LAMP, 21: PINK, 23: SKY, 25: RIND, 29: BAD, 31: PLUM, 33: MELON, 37: LAMP, 39: RIND, 41: SKY, 43: MELON}
WARPS = {20: RIND, 22: LAMP, 24: BAD, 29: SPROUT, 31: ORANGE, 33: PLUM, 38: SKY, 40: MELON, 42: CREAM}
STATS = {19: LAMP, 21: RIND, 23: BAD, 25: SKY, 37: (184, 166, 204, 255), 39: SKY, 41: RIND, 43: PINK}


# ---------------------------------------------------------------- фоны

def rows_bar(c, first_row, last_row):
    """Мягкая подложка под рядами кнопок."""
    _, y0 = slot_xy(first_row * 9)
    _, y1 = slot_xy(last_row * 9)
    c.rr(12, y0 - 5, W - 12, y1 + 21, 7, fill=mix(PANEL, BAR, 0.65), outline=mix(BAR_EDGE, PANEL, 0.35))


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


def bg_warps():
    c = panel(RIND, SKY)
    rows_bar(c, 2, 4)
    # пунктир «тропинок» между точками, как на карте
    pts = [slot_xy(i) for i in (20, 22, 24, 33, 31, 29, 38, 40, 42)]
    for (ax, ay), (bx, by) in zip(pts, pts[1:]):
        ax, ay, bx, by = ax + 8, ay + 8, bx + 8, by + 8
        steps = int(max(abs(bx - ax), abs(by - ay)))
        for k in range(0, steps, 3):
            t = k / max(1, steps)
            px, py = ax + (bx - ax) * t, ay + (by - ay) * t
            c.d.rectangle([int(px * S), int(py * S), int(px * S) + 1, int(py * S) + 1], fill=alpha(DPAPER, 0.8))
    for i, col in WARPS.items():
        c.pad(i, col)
    # «вы здесь»-флажок в правом верхнем углу
    x, y = 150, 21
    c.d.rectangle([x * S, y * S, x * S + 1, (y + 12) * S], fill=CREAM)
    c.d.polygon([((x + 1) * S, y * S), ((x + 9) * S, (y + 3) * S), ((x + 1) * S, (y + 6) * S)], fill=MELON)
    c.pad(49, CREAM)
    return c


def bg_stats():
    c = panel(LAMP, MELON)
    profile_slot(c, 4, PLUM)
    rows_bar(c, 2, 4)
    # ряд 3 — столбики диаграммы
    _, y3 = slot_xy(27)
    base = y3 + 16
    heights = [6, 10, 8, 13, 9, 15, 11, 7, 12, 14, 9, 5, 10, 13, 8, 11, 6, 12, 15, 9, 7, 13, 10, 8, 12, 6, 11, 14, 9, 7]
    cols = [LAMP, RIND, BAD, SKY, PLUM, PINK]
    x = 20
    for k, h in enumerate(heights):
        if x + 3 > W - 20:
            break
        col = cols[k % len(cols)]
        c.rr(x, base - h, x + 3, base, 1, fill=mix(col, PANEL, 0.25))
        c.d.rectangle([x * S, (base - h) * S, (x + 3) * S - 1, (base - h) * S], fill=alpha(CREAM, 0.6))
        x += 5
    c.d.line([20 * S, base * S, (W - 20) * S, base * S], fill=BAR_EDGE, width=2)
    for i, col in STATS.items():
        c.pad(i, col)
    c.pad(49, CREAM)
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


@icons.add("stats")
def _(d, img):
    d.rectangle([3, 28, 29, 30], fill=LGRAY)
    for x, h, col in ((5, 9, SKY), (12, 15, RIND), (19, 11, LAMP), (24, 21, MELON)):
        d.rectangle([x, 28 - h, x + 4, 28], fill=col)
    d.line([(6, 14), (13, 9), (20, 12), (27, 3)], fill=FLAT(CREAM), width=1)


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


@icons.add("warps")
def _(d, img):
    # компас
    d.ellipse([3, 3, 29, 29], fill=DGOLD)
    d.ellipse([6, 6, 26, 26], fill=PAPER)
    d.polygon([(16, 7), (19, 16), (16, 16)], fill=MELON)
    d.polygon([(16, 25), (13, 16), (16, 16)], fill=LGRAY)
    d.polygon([(16, 7), (13, 16), (16, 16)], fill=BAD)
    d.polygon([(16, 25), (19, 16), (16, 16)], fill=GRAY)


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


@icons.add("back")
def _(d, img):
    d.polygon([(3, 16), (14, 5), (14, 11), (28, 11), (28, 21), (14, 21), (14, 27)], fill=CREAM)


@icons.add("soon")
def _(d, img):
    # песочные часы
    d.rectangle([7, 3, 25, 6], fill=BROWN)
    d.rectangle([7, 26, 25, 29], fill=BROWN)
    d.polygon([(9, 6), (23, 6), (17, 16), (23, 26), (9, 26), (15, 16)], fill=(200, 220, 235, 255))
    d.polygon([(11, 8), (21, 8), (16, 14)], fill=LAMP)
    d.polygon([(16, 19), (21, 25), (11, 25)], fill=LAMP)


# --- варпы

@icons.add("warp_spawn")
def _(d, img):
    d.rounded_rectangle([3, 14, 29, 27], 3, fill=MELON)
    d.rounded_rectangle([3, 9, 12, 16], 2, fill=WHITE)
    d.rectangle([3, 24, 29, 28], fill=DBROWN)
    d.rectangle([12, 15, 29, 18], fill=WHITE)


@icons.add("warp_market")
def _(d, img):
    # лавка с полосатым навесом
    for k in range(6):
        d.rectangle([2 + k * 5, 6, 6 + k * 5, 12], fill=MELON if k % 2 == 0 else WHITE)
    d.rectangle([4, 12, 27, 28], fill=BROWN)
    d.rectangle([7, 15, 24, 21], fill=PAPER)
    for x, col in ((9, EMERALD), (14, GOLD), (19, MELON)):
        d.ellipse([x, 16, x + 3, 19], fill=col)
    d.rectangle([4, 25, 27, 28], fill=DBROWN)


@icons.add("warp_arena")
def _(d, img):
    d.polygon([(16, 2), (28, 7), (26, 19), (16, 29), (6, 19), (4, 7)], fill=SKY)
    d.polygon([(16, 6), (24, 9), (23, 18), (16, 25), (9, 18), (8, 9)], fill=(70, 110, 170, 255))
    d.polygon([(21, 9), (23, 11), (13, 21), (11, 19)], fill=STEEL)
    d.polygon([(11, 9), (9, 11), (19, 21), (21, 19)], fill=STEEL)


@icons.add("warp_farm")
def _(d, img):
    d.rectangle([2, 22, 29, 29], fill=DBROWN)
    for x in (5, 12, 19, 26):
        d.line([(x, 22), (x, 9)], fill=SPROUT, width=1)
        d.ellipse([x - 2, 4, x + 2, 12], fill=GOLD)
    d.ellipse([20, 16, 29, 24], fill=GREEN)
    d.line([(21, 18), (28, 18)], fill=FLAT(DGREEN))


@icons.add("warp_nether")
def _(d, img):
    d.rectangle([5, 2, 26, 30], fill=(40, 20, 50, 255))
    d.rectangle([9, 6, 22, 26], fill=(150, 70, 220, 255))
    d.line([(12, 9), (18, 15), (13, 21)], fill=FLAT((210, 150, 255, 255)))
    d.polygon([(3, 30), (8, 22), (11, 30)], fill=ORANGE)
    d.polygon([(21, 30), (25, 20), (29, 30)], fill=NETHER)


@icons.add("warp_end")
def _(d, img):
    d.ellipse([4, 4, 28, 28], fill=(30, 140, 110, 255))
    d.ellipse([9, 9, 23, 23], fill=(120, 220, 170, 255))
    d.ellipse([13, 12, 19, 20], fill=ENDC)


@icons.add("warp_event")
def _(d, img):
    d.polygon([(4, 29), (10, 11), (21, 22)], fill=LAMP)
    d.line([(7, 22), (13, 16)], fill=FLAT(MELON), width=2)
    for x, y, col in ((19, 4, MELON), (26, 9, SKY), (23, 15, RIND), (14, 6, PLUM), (28, 3, LAMP)):
        d.rectangle([x, y, x + 2, y + 2], fill=col)


@icons.add("warp_pin")
def _(d, img):
    d.ellipse([7, 2, 25, 20], fill=MELON)
    d.polygon([(9, 15), (23, 15), (16, 30)], fill=MELON)
    d.ellipse([12, 7, 20, 15], fill=WHITE)


# --- статистика

@icons.add("stat_time")
def _(d, img):
    d.ellipse([3, 3, 29, 29], fill=GOLD)
    d.ellipse([6, 6, 26, 26], fill=PAPER)
    d.line([(16, 16), (16, 9)], fill=FLAT(OUTLINE), width=2)
    d.line([(16, 16), (21, 19)], fill=FLAT(MELON), width=2)


@icons.add("stat_distance")
def _(d, img):
    d.polygon([(8, 4), (17, 4), (17, 18), (28, 21), (28, 28), (6, 28)], fill=BROWN)
    d.rectangle([6, 25, 28, 28], fill=DBROWN)
    d.line([(9, 10), (15, 10)], fill=FLAT(PAPER))
    for k, x in enumerate((1, 4)):
        d.line([(x, 14 + k * 4), (x + 3, 14 + k * 4)], fill=FLAT(RIND))


@icons.add("stat_mobs")
def _(d, img):
    d.rectangle([5, 4, 27, 26], fill=(80, 160, 80, 255))
    d.rectangle([8, 11, 13, 15], fill=OUTLINE)
    d.rectangle([19, 11, 24, 15], fill=OUTLINE)
    d.rectangle([12, 18, 20, 21], fill=(50, 110, 55, 255))
    d.rectangle([5, 4, 27, 8], fill=(60, 130, 65, 255))


@icons.add("stat_players")
def _(d, img):
    d.polygon([(25, 3), (29, 3), (29, 7), (12, 24), (8, 20)], fill=STEEL)
    d.polygon([(4, 20), (8, 16), (16, 24), (12, 28)], fill=SKY)
    d.ellipse([2, 26, 7, 31], fill=GOLD)
    d.ellipse([18, 18, 30, 30], fill=LAMP)
    d.rectangle([23, 21, 25, 27], fill=FLAT(DGOLD))


@icons.add("stat_deaths")
def _(d, img):
    # надгробие с ростком
    d.rounded_rectangle([7, 5, 25, 29], 8, fill=STONE)
    d.rectangle([7, 18, 25, 29], fill=STONE)
    d.line([(16, 10), (16, 20)], fill=FLAT(DSTONE), width=2)
    d.line([(12, 13), (20, 13)], fill=FLAT(DSTONE), width=2)
    d.rectangle([3, 27, 29, 30], fill=GREEN)


@icons.add("stat_fish")
def _(d, img):
    d.ellipse([5, 9, 25, 23], fill=SKY)
    d.polygon([(6, 16), (0, 9), (0, 23)], fill=WATER)
    d.ellipse([10, 13, 22, 20], fill=(160, 215, 255, 255))
    d.point([(21, 14)], fill=FLAT(OUTLINE))
    d.polygon([(13, 9), (19, 5), (19, 10)], fill=WATER)


@icons.add("stat_trades")
def _(d, img):
    d.polygon([(16, 2), (26, 10), (26, 22), (16, 30), (6, 22), (6, 10)], fill=EMERALD)
    d.polygon([(16, 7), (21, 11), (21, 21), (16, 25), (11, 21), (11, 11)], fill=(120, 235, 160, 255))
    d.line([(16, 7), (16, 25)], fill=FLAT(DEMERALD))


@icons.add("stat_bred")
def _(d, img):
    d.polygon([(16, 29), (3, 15), (3, 8), (9, 3), (16, 9), (23, 3), (29, 8), (29, 15)], fill=PINK)
    d.ellipse([7, 7, 12, 12], fill=FLAT(WHITE))


if __name__ == "__main__":
    if os.path.isdir(ROOT):
        shutil.rmtree(ROOT)
    save_backgrounds(ROOT, "menu", [("main", bg_main()), ("warps", bg_warps()), ("stats", bg_stats())])
    save_icons(ROOT, "menu", icons)
    save_pack(ROOT, "Arbuzik Land — меню навигации", icons.items["warps"])
    if len(sys.argv) > 1:
        copy_to_mod(ROOT, sys.argv[1], ["font/menu.json", "textures/font/menu", "textures/item/menu",
                                         "models/item/menu", "items/menu"])
    print(len(icons.items), "кнопок, фоны: main/warps/stats")
