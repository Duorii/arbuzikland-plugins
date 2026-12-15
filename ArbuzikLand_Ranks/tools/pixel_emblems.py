"""Пиксельные плашки и значки рангов и ролей (по референсу юзера от 2026-12-15).

Плашка: тёмный контур со скошенными углами, цветная рамка с кантом, тёмное поле,
значок внутри слева и крупное светлое название пиксельным шрифтом.
Картинка 18 px высотой = 9 px строки чата, ровно ×2: при GUI-масштабе 2 и 4 пиксель
в пиксель, при 3 пиксели только повторяются (ни один не выпадает).

Id значков исторические: sword = Воин (рисуется шлем), shield = Рыцарь (рисуется меч),
scroll = Колдун (кристаллы), rune = Чародей (руна).
"""
from PIL import Image

ICON = 12          # значок 12×12
H = 18             # высота плашки
OUTLINE = (24, 16, 22, 255)
TEXT = (250, 236, 206, 255)

# ---- значки: '.' пусто, буква — цвет из палитры; контур дорисовывается сам ----
SPRITES = {
    "sprout": ("""
        ............
        ........LLL.
        .LLL...LLLL.
        LLLLL.LLLDL.
        LDDLLgLDLL..
        .LLDDgDLL...
        ...LLgL.....
        .....g......
        .....g......
        ...BBgBB....
        .BBBBBBBBB..
        BbBBbBBbBBb.
    """, {"L": (130, 214, 80, 255), "D": (70, 150, 50, 255), "g": (90, 170, 60, 255),
          "B": (150, 100, 60, 255), "b": (110, 70, 42, 255)}),
    # Воин — шлем гоплита
    "sword": ("""
        ....OOOO....
        ..OOooOOOO..
        .OooOOOOOOO.
        .OoOOOOOOOO.
        OOOOOOOOOOOO
        OOkkkkkkkkOO
        OOOOOkkOOOOO
        .OOOOkkOOOO.
        .OOOOkkOOOO.
        .OOO.kk.OOO.
        ..OO....OO..
        ............
    """, {"O": (214, 120, 52, 255), "o": (250, 180, 110, 255), "k": (40, 22, 14, 255)}),
    # Рыцарь — меч по диагонали
    "shield": ("""
        ..........WW
        .........WWS
        ........WWS.
        .......WWS..
        ......WWS...
        .....WWS....
        .Y..WWS.....
        ..YWWS......
        ...YS.......
        ..HYY.......
        .HH..Y......
        HH..........
    """, {"W": (235, 240, 248, 255), "S": (150, 165, 185, 255), "Y": (220, 170, 70, 255),
          "H": (130, 84, 52, 255)}),
    # Колдун — друза кристаллов
    "scroll": ("""
        .....L......
        ....LLP.....
        ....LPPD....
        .L..LPPD..L.
        LLP.LPPD.LLP
        LPPDLPPDLLPD
        LPPDLPPDLPPD
        .PPDLPPD.PD.
        .PD.LPPD.PD.
        ..D..PD..D..
        ............
        ............
    """, {"L": (220, 180, 255, 255), "P": (160, 100, 240, 255), "D": (100, 55, 175, 255)}),
    # Чародей — светящаяся руна-ромб
    "rune": ("""
        .....CC.....
        ....CwwC....
        ...C....C...
        ..C..CC..C..
        .C..CwwC..C.
        CwC.w..w.CwC
        CwC.w..w.CwC
        .C..CwwC..C.
        ..C..CC..C..
        ...C....C...
        ....CwwC....
        .....CC.....
    """, {"C": (70, 230, 230, 255), "w": (210, 255, 255, 255)}),
    "youtube": ("""
        ............
        ............
        .RRRRRRRRRR.
        RRRRRRRRRRRR
        RRRRWRRRRRRR
        RRRRWWWRRRRR
        RRRRWWWWRRRR
        RRRRWWWRRRRR
        RRRRWRRRRRRR
        RRRRRRRRRRRR
        .RRRRRRRRRR.
        ............
    """, {"R": (235, 40, 40, 255), "W": (255, 255, 255, 255)}),
    "twitch": ("""
        ............
        PPPPPPPPPPP.
        PWWWWWWWWWP.
        PWWPWWPWWWP.
        PWWPWWPWWWP.
        PWWPWWPWWWP.
        PWWWWWWWWWP.
        PWWWWWWWWPP.
        PPPPWPPPPP..
        ...PWP......
        ...PP.......
        ............
    """, {"P": (145, 70, 255, 255), "W": (255, 255, 255, 255)}),
    # Тик-Ток — нота; голубая и розовая тени дорисовываются в _rows()
    "tiktok": ("""
        ............
        ......WW....
        ......WWW...
        ......WWWW..
        ......WW.WW.
        ......WW....
        ......WW....
        ..WWWWWW....
        .WWWWWWW....
        .WWWWWWW....
        ..WWWWW.....
        ............
    """, {"W": (255, 255, 255, 255)}),
    "admin": ("""
        ............
        Y....Y....Y.
        YY..YYY..YY.
        YYY.YYY.YYY.
        YYYYYYYYYYY.
        YYYYYRYYYYY.
        YYYYRRRYYYY.
        YYYYYRYYYYY.
        ydydydydydy.
        YYYYYYYYYYY.
        ............
        ............
    """, {"Y": (255, 205, 60, 255), "y": (255, 235, 150, 255), "d": (200, 140, 30, 255),
          "R": (220, 30, 50, 255)}),
    # Модератор — щит с галочкой
    "moder": ("""
        .SSSSSSSSSS.
        .SBBBBBBBBS.
        .SBBBBBBBWS.
        .SBBBBBBWWS.
        .SBWBBBWWBS.
        .SBWWBWWBBS.
        .SBBWWWBBBS.
        ..SBBWBBBS..
        ..SBBBBBBS..
        ...SBBBBS...
        ....SBBS....
        .....SS.....
    """, {"S": (200, 215, 235, 255), "B": (50, 120, 230, 255), "W": (255, 255, 255, 255)}),
    # Хелпер — облачко с вопросом
    "helper": ("""
        ............
        ..CCCCCCC...
        .CCCKKKCCC..
        .CCKCCCKCC..
        .CCCCCCKCC..
        .CCCCCKCCC..
        .CCCCKCCCC..
        .CCCCCCCCC..
        ..CCCKCCC...
        ..CC........
        .C..........
        ............
    """, {"C": (245, 230, 200, 255), "K": (70, 45, 30, 255)}),
}

NO_OUTLINE = {"rune"}     # светящаяся руна — без тёмного контура


def _rows(name):
    art, pal = SPRITES[name]
    rows = [r.strip() for r in art.strip().splitlines()]
    assert len(rows) == ICON and all(len(r) == ICON for r in rows), name
    if name == "tiktok":  # фирменный сдвиг цветов: голубой влево-вверх, розовый вправо-вниз
        filled = {(x, y) for y, r in enumerate(rows) for x, ch in enumerate(r) if ch != "."}
        rows = [list(r) for r in rows]
        for (x, y) in sorted(filled):
            for dx, dy, c in ((-1, -1, "c"), (1, 1, "r")):
                nx, ny = x + dx, y + dy
                if 0 <= nx < ICON and 0 <= ny < ICON and rows[ny][nx] == ".":
                    rows[ny][nx] = c
        rows = ["".join(r) for r in rows]
        pal = dict(pal, c=(37, 244, 238, 255), r=(254, 44, 85, 255))
    return rows, pal


def sprite(name, scale=1):
    """Значок name: 12×12 (×scale) с контуром."""
    rows, pal = _rows(name)
    img = Image.new("RGBA", (ICON, ICON), (0, 0, 0, 0))
    filled = {(x, y) for y, r in enumerate(rows) for x, ch in enumerate(r) if ch != "."}
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch != ".":
                img.putpixel((x, y), pal[ch])
            elif name not in NO_OUTLINE and any(
                    (x + dx, y + dy) in filled for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                img.putpixel((x, y), OUTLINE)
    return img.resize((ICON * scale, ICON * scale), Image.NEAREST)


# ---- пиксельный шрифт 5 px (в плашке увеличен ×2) ----
FONT = {
    "А": [".#.", "#.#", "###", "#.#", "#.#"],
    "Б": ["###", "#..", "##.", "#.#", "##."],
    "В": ["##.", "#.#", "##.", "#.#", "##."],
    "Д": [".###.", ".#.#.", ".#.#.", "#####", "#...#"],
    "Е": ["###", "#..", "##.", "#..", "###"],
    "И": ["#..#", "#..#", "#.##", "##.#", "#..#"],
    "Й": [".##.", "....", "#..#", "#.##", "##.#"],
    "К": ["#..#", "#.#.", "##..", "#.#.", "#..#"],
    "Л": [".###", ".#.#", ".#.#", ".#.#", "##.#"],
    "М": ["#...#", "##.##", "#.#.#", "#...#", "#...#"],
    "Н": ["#..#", "#..#", "####", "#..#", "#..#"],
    "О": [".##.", "#..#", "#..#", "#..#", ".##."],
    "П": ["####", "#..#", "#..#", "#..#", "#..#"],
    "Р": ["###.", "#..#", "###.", "#...", "#..."],
    "С": [".###", "#...", "#...", "#...", ".###"],
    "Т": ["###", ".#.", ".#.", ".#.", ".#."],
    "У": ["#..#", "#..#", ".###", "...#", "###."],
    "Х": ["#..#", "#..#", ".##.", "#..#", "#..#"],
    "Ц": ["#.#.", "#.#.", "#.#.", "####", "...#"],
    "Ч": ["#..#", "#..#", ".###", "...#", "...#"],
    "Ы": ["#...#", "#...#", "##..#", "#.#.#", "##..#"],
    "Ь": ["#...", "#...", "###.", "#..#", "###."],
    "Ю": ["#.##.", "#.#.#", "###.#", "#.#.#", "#.##."],
    "Я": [".###", "#..#", ".###", ".#.#", "#..#"],
    "-": ["...", "...", "###", "...", "..."],
    # латиница для YouTube / Twitch / TikTok
    "Y": ["#.#", "#.#", ".#.", ".#.", ".#."],
    "T": ["###", ".#.", ".#.", ".#.", ".#."],
    "K": ["#..#", "#.#.", "##..", "#.#.", "#..#"],
    "o": ["...", ".#.", "#.#", "#.#", ".#."],
    "u": ["...", "#.#", "#.#", "#.#", ".##"],
    "b": ["#..", "##.", "#.#", "#.#", "##."],
    "e": ["...", ".#.", "###", "#..", ".##"],
    "w": [".....", "#...#", "#.#.#", "#.#.#", ".#.#."],
    "i": ["#", ".", "#", "#", "#"],
    "t": [".#.", "###", ".#.", ".#.", "..#"],
    "c": ["...", ".##", "#..", "#..", ".##"],
    "h": ["#..", "#..", "##.", "#.#", "#.#"],
    "k": ["#..", "#.#", "##.", "#.#", "#.#"],
}


def text_width(s):
    return sum(len(FONT[ch][0]) for ch in s) + len(s) - 1


def _shade(c, k):
    """k > 0 — светлее, k < 0 — темнее."""
    t = (255, 255, 255) if k > 0 else (0, 0, 0)
    k = abs(k)
    return tuple(round(c[i] + (t[i] - c[i]) * k) for i in range(3)) + (255,)


def plate(title, frame, field, icon=None):
    """Плашка 18 px: контур со скосами, рамка frame с кантом, поле field, значок и название."""
    S = 2                                   # буквы шрифта ×2
    tw = text_width(title) * S
    left = 3 + 2 + (ICON + 3 if icon else 2)
    W = left + tw + 1 + 6
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    hi, mid, lo = _shade(frame, 0.30), frame, _shade(frame, -0.30)
    edge = _shade(frame, -0.72)
    for y in range(H):
        for x in range(W):
            cx, cy = min(x, W - 1 - x), min(y, H - 1 - y)
            if cx + cy < 2:                 # скос углов
                continue
            d = min(cx, cy)
            if d == 0 or cx + cy == 2:
                c = edge
            elif d <= 2:
                if cy <= cx:                # верх/низ рамки
                    c = hi if y < H // 2 else lo
                else:                       # бока
                    c = mid if d == 1 else (hi if x < W // 2 else lo)
            else:
                c = field
            img.putpixel((x, y), c)
    # заклёпки в углах рамки
    for (x, y) in ((2, 2), (W - 3, 2), (2, H - 3), (W - 3, H - 3)):
        img.putpixel((x, y), _shade(frame, 0.55))
    # лёгкая фактура поля
    tex = _shade(field, -0.18)
    for y in range(3, H - 3):
        for x in range(3, W - 3):
            if (x * 7 + y * 13) % 23 == 0:
                img.putpixel((x, y), tex)
    if icon:
        img.alpha_composite(sprite(icon), (5, 3))
    # название: светлые буквы ×2 с тенью на пиксель вниз-вправо
    shadow = _shade(field, -0.6)
    for color, off in ((shadow, 1), (TEXT, 0)):
        tx = left
        for ch in title:
            g = FONT[ch]
            for gy, row in enumerate(g):
                for gx, p in enumerate(row):
                    if p == "#":
                        for sy in range(S):
                            for sx in range(S):
                                img.putpixel((tx + gx * S + sx + off, 4 + gy * S + sy + off), color)
            tx += (len(g[0]) + 1) * S
    return img
