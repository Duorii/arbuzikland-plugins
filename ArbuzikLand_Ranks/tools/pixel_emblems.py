"""Пиксельные значки рангов и ролей 9×9.

Рисуются по клеткам, как буквы шрифта Minecraft: в чате один пиксель значка = один пиксель
строки, поэтому значок не мылится ни при каком масштабе интерфейса. Тёмный контур
добавляется сам вокруг закрашенных клеток. В файлы значки идут увеличенными в SCALE раз.
"""
from PIL import Image

SIZE = 9
SCALE = 4
OUTLINE = (28, 18, 32, 255)

# ---- рисунки: '.' пусто, буква — цвет из палитры значка ----
SPRITES = {
    # Крестьянин — росток из земли
    "sprout": ("""
        .........
        .LL...LL.
        LLLL.LLLL
        .LDLgLDL.
        ...LgL...
        ....g....
        ....g....
        .BBBBBBB.
        BbBBbBBbB
    """, {"L": (150, 226, 96, 255), "D": (74, 160, 60, 255), "g": (96, 180, 70, 255),
          "B": (150, 96, 60, 255), "b": (112, 70, 44, 255)}),
    # Воин — меч остриём вверх-вправо
    "sword": ("""
        .........
        ......WW.
        .....WSW.
        ....WSW..
        .Y.WSW...
        ..YSW....
        ..HYY....
        .H...Y...
        .........
    """, {"W": (235, 245, 255, 255), "S": (140, 180, 215, 255), "Y": (255, 200, 70, 255),
          "H": (130, 84, 52, 255)}),
    # Рыцарь — щит с крестом
    "shield": ("""
        .........
        .YYYYYYY.
        .YRRWRRY.
        .YRRWRRY.
        .YWWWWWY.
        .YRRWRRY.
        ..YRWRY..
        ...YWY...
        ....Y....
    """, {"Y": (255, 196, 80, 255), "R": (200, 70, 60, 255), "W": (255, 240, 210, 255)}),
    # Колдун — кристалл (просьба юзера: посох или кристалл)
    "scroll": ("""
        ....H....
        ...HLP...
        ..HLPPD..
        ..LPPDD..
        ..PPPDD..
        ..PPDDD..
        ...PDD...
        ....D....
        .........
    """, {"H": (255, 240, 255, 255), "L": (225, 190, 255, 255), "P": (180, 120, 255, 255),
          "D": (120, 70, 200, 255)}),
    # Чародей — рунный камень со светящейся руной
    "rune": ("""
        .........
        ..SSSSS..
        .SKsKsKS.
        .SsKKKsS.
        .SssKssS.
        .SssKssS.
        .SssKssS.
        ..SSSSS..
        .........
    """, {"S": (150, 132, 170, 255), "s": (104, 88, 124, 255), "K": (255, 70, 100, 255)}),
    # Ютуб — красная кнопка «плей»
    "youtube": ("""
        .........
        ..RRRRR..
        .RRWRRRR.
        .RRWWRRR.
        .RRWWWRR.
        .RRWWRRR.
        .RRWRRRR.
        ..RRRRR..
        .........
    """, {"R": (255, 50, 50, 255), "W": (255, 255, 255, 255)}),
    # Тик-Ток — нота; голубая и красная тень дорисовываются в sprite()
    "tiktok": ("""
        .........
        .....WW..
        .....WWW.
        .....W.W.
        .....W...
        ..WWWW...
        .WWWWW...
        ..WWW....
        .........
    """, {"W": (255, 255, 255, 255)}),
    # Твич — фиолетовое облачко с двумя чёрточками
    "twitch": ("""
        .........
        .PPPPPPP.
        .PPPPPPP.
        .PPWPWPP.
        .PPWPWPP.
        .PPPPPPP.
        .PPPPPP..
        .PP......
        .........
    """, {"P": (169, 112, 255, 255), "W": (255, 255, 255, 255)}),
    # Админ — корона
    "admin": ("""
        .........
        .........
        .Y..Y..Y.
        .YY.Y.YY.
        .YYYYYYY.
        .YRYYYRY.
        .YYYYYYY.
        .........
        .........
    """, {"Y": (255, 205, 60, 255), "R": (255, 77, 109, 255)}),
    # Модер — молот
    "moder": ("""
        .........
        .GGGGGGG.
        .GgGGGgG.
        .GGGGGGG.
        ....B....
        ....B....
        ....B....
        ....B....
        .........
    """, {"G": (255, 183, 3, 255), "g": (200, 130, 0, 255), "B": (140, 90, 56, 255)}),
    # Хелпер — знак вопроса в круге
    "helper": ("""
        .........
        ..BBBBB..
        .BBWWWBB.
        .BWBBBWB.
        .BBBBWBB.
        .BBBWBBB.
        .BBBBBBB.
        ..BBWBB..
        .........
    """, {"B": (90, 170, 220, 255), "W": (255, 255, 255, 255)}),
}


def sprite(name, scale=SCALE):
    """Значок name как картинка (SIZE*scale)², с контуром."""
    art, pal = SPRITES[name]
    rows = [r.strip() for r in art.strip().splitlines()]
    assert len(rows) == SIZE and all(len(r) == SIZE for r in rows), name
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    filled = {(x, y) for y, r in enumerate(rows) for x, ch in enumerate(r) if ch != "."}
    if name == "tiktok":  # фирменный сдвиг цветов: голубой влево-вверх, красный вправо-вниз
        rows = [list(r) for r in rows]
        for (x, y) in sorted(filled):
            for (dx, dy, c) in ((-1, 0, "c"), (1, 1, "r")):
                nx, ny = x + dx, y + dy
                if 0 <= nx < SIZE and 0 <= ny < SIZE and rows[ny][nx] == ".":
                    rows[ny][nx] = c
        rows = ["".join(r) for r in rows]
        pal = dict(pal, c=(37, 244, 238, 255), r=(254, 44, 85, 255))
        filled = {(x, y) for y, r in enumerate(rows) for x, ch in enumerate(r) if ch != "."}
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch != ".":
                img.putpixel((x, y), pal[ch])
            elif any((x + dx, y + dy) in filled for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                img.putpixel((x, y), OUTLINE)
    return img.resize((SIZE * scale, SIZE * scale), Image.NEAREST)
