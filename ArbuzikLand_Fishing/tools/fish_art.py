"""Пиксельные рыбы 32×32 для ArbuzikLand_Fishing: у каждого вида своя форма, цвета и узор.

Рыба рисуется сбоку, головой влево. Тело — профиль по длине (форма), спина темнее брюха,
тёмный контур, блик сверху, глаз. Узоры: полосы, пятна, неон, бэнды и т. д.
"""
import math
from PIL import Image

N = 32
OUT = (24, 16, 34, 255)


def rgb(h):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


def light(c, k):
    return mix(c, (255, 255, 255, 255), k)


def dark(c, k):
    return mix(c, (0, 0, 0, 255), k)


# Форма: (длина тела в долях холста, макс. полувысота, функция профиля, хвост)
def prof_torpedo(t):
    return math.sin(math.pi * min(1, t ** 0.75)) ** 0.8 if t < 1 else 0


def prof_deep(t):
    return math.sin(math.pi * min(1, t ** 0.85)) ** 0.55


def prof_long(t):
    return (0.55 + 0.45 * math.sin(math.pi * t ** 0.9)) * (1 - max(0, t - 0.8) * 2.2) if t < 1 else 0


def prof_round(t):
    return math.sqrt(max(0, 1 - (2 * t - 1) ** 2))


def prof_head(t):
    # большая голова, тонкий хвост (сом, удильщик, макрурус)
    return max(0.08, (1 - t) ** 0.6 * math.sin(math.pi * min(1, (t + 0.08) ** 0.5)))


SHAPES = {
    #           длина  полувыс  профиль        хвост
    "torpedo": (0.76, 6.0, prof_torpedo, "fork"),
    "slim":    (0.76, 4.8, prof_torpedo, "fork"),
    "deep":    (0.66, 7.6, prof_deep, "fan"),
    "disc":    (0.56, 9.5, prof_round, "fan"),
    "round":   (0.62, 9.0, prof_round, "small"),
    "long":    (0.80, 4.2, prof_long, "fan"),
    "eel":     (0.92, 2.4, lambda t: 1 - t * 0.6, "none"),
    "flat":    (0.64, 7.0, prof_round, "fan"),
    "head":    (0.76, 6.5, prof_head, "small"),
    "shark":   (0.78, 5.0, prof_torpedo, "shark"),
    "spear":   (0.70, 5.0, prof_torpedo, "moon"),
    "tiny":    (0.66, 5.0, prof_torpedo, "fork"),
}


class Fish:
    def __init__(self, shape, back, belly, fin, pattern=None, accent=None, extra=(), scale=1.0):
        self.shape = shape
        self.back = rgb(back)
        self.belly = rgb(belly)
        self.fin = rgb(fin)
        self.pattern = pattern
        self.accent = rgb(accent) if accent else None
        self.extra = set(extra)
        self.scale = scale


def blobs(seed, n, x0, x1, cy, hh):
    import random
    r = random.Random(seed)
    out = []
    for _ in range(n):
        out.append((r.uniform(x0 + (x1 - x0) * 0.25, x1 - 2), r.uniform(cy - hh, cy + hh * 0.6), r.uniform(1.6, 3.2)))
    return out


def draw(f: Fish, seed=0):
    length, hh, prof, tail = SHAPES[f.shape]
    length *= f.scale
    hh *= f.scale ** 0.5
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    px = img.load()
    cy = 16.0
    total = N - 4
    x0 = 2 + (total - total * length - (6 if tail != "none" else 0)) / 2 + (2 if "spear" in f.extra else 0)
    x1 = x0 + total * length
    mask = {}

    def put(x, y, c):
        if 0 <= x < N and 0 <= y < N:
            px[x, y] = c
            mask[(x, y)] = True

    wave = f.shape == "eel"
    # тело
    for x in range(N):
        t = (x + 0.5 - x0) / (x1 - x0)
        if t < 0 or t > 1:
            continue
        h = hh * prof(t)
        off = math.sin(t * math.pi * 2.2) * 2.2 if wave else 0
        top = cy - h + off
        bot = cy + h * (0.92 if f.shape not in ("round", "disc") else 1) + off
        for y in range(N):
            yc = y + 0.5
            if top <= yc <= bot:
                v = (yc - top) / max(0.5, bot - top)  # 0 — спина, 1 — брюхо
                c = mix(f.back, f.belly, max(0, min(1, (v - 0.25) / 0.55)))
                put(x, y, c)
    body = dict(mask)

    # хвост
    if tail != "none":
        tx = int(x1) - 1
        th = max(3, hh * 0.95)
        for i in range(7 if tail != "small" else 5):
            x = tx + i
            if tail == "fork":
                for y in range(N):
                    d = abs(y + 0.5 - cy)
                    if (i * 0.75 + 0.6) >= d >= max(0, i * 0.75 - 2.2) and d <= th:
                        put(x, y, f.fin)
            elif tail in ("fan", "small"):
                hgt = (1.2 + i * (0.9 if tail == "fan" else 0.7))
                for y in range(N):
                    if abs(y + 0.5 - cy) <= min(th, hgt):
                        put(x, y, f.fin if i > 0 else mix(f.fin, f.back, 0.5))
            elif tail == "moon":
                for y in range(N):
                    d = abs(y + 0.5 - cy)
                    if i * 1.3 + 0.8 >= d >= i * 1.3 - 1.6:
                        put(x, y, f.fin)
            elif tail == "shark":
                for y in range(N):
                    d = y + 0.5 - cy
                    if (-i * 1.5 - 1 <= d <= 1.2 + i * 0.55):
                        put(x, y, f.back if d < 0 else f.fin)

    # спинной и брюшной плавники
    if f.shape not in ("eel",):
        mid = x0 + (x1 - x0) * (0.42 if f.shape != "shark" else 0.38)
        w = 6 if f.shape not in ("tiny",) else 4
        spiky = "spiky" in f.extra
        for i in range(w):
            x = int(mid) + i - 1
            t = (x + 0.5 - x0) / (x1 - x0)
            if not 0 <= t <= 1:
                continue
            top = cy - hh * prof(t)
            fh = (2.6 if f.shape != "shark" else 4.2) * (1 - i / w) + 0.6
            if spiky:
                fh = 4.5 if i % 2 == 0 else 2
            for y in range(int(top - fh), int(top) + 1):
                if (x, y) not in body:
                    put(x, y, f.fin)
        if f.shape not in ("shark", "spear", "tiny"):
            for i in range(3):
                x = int(mid) + i + 1
                t = (x + 0.5 - x0) / (x1 - x0)
                bot = cy + hh * prof(t) * 0.92
                for y in range(int(bot), int(bot + 2.2 - i * 0.6) + 1):
                    if (x, y) not in body:
                        put(x, y, f.fin)

    # узоры
    acc = f.accent or dark(f.back, 0.35)
    p = f.pattern
    spots = blobs(seed, 4, x0, x1, cy, hh) if p == "patches" else []
    for (x, y) in body:
        t = (x + 0.5 - x0) / (x1 - x0)
        if t < 0.18:
            continue  # голова без узора
        if p == "stripes" and int(t * 10) % 3 == 0 and y < cy + 3:
            px[x, y] = acc
        elif p == "bands" and int(t * 7) in (2, 4) :
            px[x, y] = acc
        elif p == "neon" and abs(y + 0.5 - cy + 1) < 1.1:
            px[x, y] = acc
        elif p == "spots" and (x * 7 + y * 13) % 9 == 0:
            px[x, y] = acc
        elif p == "dots" and (x * 5 + y * 3) % 7 == 0 and y < cy + 2:
            px[x, y] = acc
        elif p == "waves" and y < cy and (x + int(math.sin(y) * 2)) % 4 == 0:
            px[x, y] = acc
        elif p == "scales" and y < cy + 3 and (x + (y // 2) % 2 * 2) % 4 == 0 and y % 2 == 0:
            px[x, y] = mix(px[x, y], acc, 0.45)
        elif p == "patches" and any((x + 0.5 - bx) ** 2 + (y + 0.5 - by) ** 2 <= br * br for bx, by, br in spots):
            px[x, y] = acc
        elif p == "lionstripes" and (x + y) % 3 == 0:
            px[x, y] = acc
        elif p == "glow" and (x * 11 + y * 7) % 13 == 0:
            px[x, y] = acc
        elif p == "facets" and ((x + y) % 5 == 0 or (x - y) % 5 == 0):
            px[x, y] = light(px[x, y], 0.45)
        elif p == "amanita" and y < cy and (x * 3 + y * 5) % 8 == 0:
            px[x, y] = (250, 246, 240, 255)
        elif p == "lateral" and abs(y + 0.5 - cy) < 0.7:
            px[x, y] = acc
        elif p == "belly_red" and y > cy + 1:
            px[x, y] = acc

    # блик по спине, тень у брюха
    for (x, y) in list(body):
        if (x, y - 1) not in mask:
            px[x, y] = light(px[x, y], 0.35)
        elif (x, y + 1) not in mask:
            px[x, y] = dark(px[x, y], 0.25)

    # голова: жабра и глаз
    hx = int(x0 + (x1 - x0) * 0.17)
    for y in range(N):
        if (hx, y) in body and abs(y + 0.5 - cy) < hh * 0.55:
            px[hx, y] = dark(px[hx, y], 0.25)
    ex = int(x0 + (x1 - x0) * (0.09 if f.shape not in ("round", "disc", "head") else 0.14)) + 1
    ey = int(cy - hh * 0.28) if f.shape != "flat" else int(cy - hh * 0.45)
    if "bigeye" in f.extra:
        for dx in (0, 1):
            for dy in (0, 1):
                put(ex + dx, ey + dy, (250, 246, 240, 255))
        put(ex, ey + 1, OUT)
    else:
        put(ex, ey, (250, 246, 240, 255))
        put(ex, ey + 1, OUT) if (ex, ey + 1) in body else None
        put(ex + 1, ey, OUT)
    if "noeye" in f.extra:
        put(ex, ey, dark(f.back, 0.1))
        put(ex + 1, ey, dark(f.back, 0.1))
        if (ex, ey + 1) in mask:
            put(ex, ey + 1, dark(f.back, 0.1))

    # особые детали
    nose = int(x0)
    if "whiskers" in f.extra:
        for i in range(4):
            put(nose - i, int(cy) + 1 + i // 2, OUT)
            put(nose - i, int(cy) + 3 + i // 2, dark(f.fin, 0.2))
    if "spear" in f.extra:
        for i in range(7):
            put(nose - 1 - i, int(cy) - 1, light(f.back, 0.2))
    if "lure" in f.extra:
        put(nose + 2, int(cy - hh) - 1, OUT)
        put(nose + 1, int(cy - hh) - 2, OUT)
        put(nose, int(cy - hh) - 3, OUT)
        put(nose - 1, int(cy - hh) - 3, (255, 240, 140, 255))
        put(nose - 1, int(cy - hh) - 4, (255, 250, 200, 255))
        put(nose - 2, int(cy - hh) - 3, (255, 220, 90, 255))
    if "teeth" in f.extra:
        for i in range(0, 4, 2):
            put(nose + 1 + i, int(cy) + 1, (250, 246, 240, 255))
    if "cap" in f.extra:
        for x in range(nose - 1, nose + 9):
            for y in range(int(cy - hh) - 4, int(cy - hh) + 1):
                dx = (x - (nose + 3.5)) / 5
                dy = (y - (cy - hh + 0.5)) / 4.5
                if dx * dx + dy * dy <= 1 and y <= cy - hh + 0.5:
                    c = (220, 60, 60, 255) if "redcap" in f.extra else (180, 130, 90, 255)
                    if (x + y) % 4 == 0 and "redcap" in f.extra:
                        c = (250, 246, 240, 255)
                    put(x, y, c)
    if "crown" in f.extra:
        cx = int(x0 + (x1 - x0) * 0.28)
        top = int(cy - hh * prof(0.28)) - 2
        gold = (255, 205, 70, 255)
        for x in range(cx, cx + 6):
            put(x, top, gold)
        for x in (cx, cx + 2, cx + 5):
            put(x, top - 1, gold)
            put(x, top - 2, (255, 235, 150, 255))
        put(cx + 3, top - 1, gold)
    if "sparkle" in f.extra:
        for (x, y) in ((4, 4), (27, 6), (25, 26)):
            for d in (-1, 0, 1):
                if 0 <= x + d < N and 0 <= y < N:
                    px[x + d, y] = (255, 240, 170, 255)
                if 0 <= x < N and 0 <= y + d < N:
                    px[x, y + d] = (255, 240, 170, 255)
    if "mossy" in f.extra:
        for (x, y) in body:
            if (x * 13 + y * 7) % 11 == 0 and y < cy:
                px[x, y] = (110, 150, 60, 255)

    # контур
    out = img.copy()
    po = out.load()
    for y in range(N):
        for x in range(N):
            if px[x, y][3] == 0 and any(0 <= x + dx < N and 0 <= y + dy < N and px[x + dx, y + dy][3] > 0
                                        and px[x + dx, y + dy] != (255, 240, 170, 255)
                                        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                po[x, y] = OUT
    return out


def silhouette(img):
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    pi, po = img.load(), out.load()
    for y in range(N):
        for x in range(N):
            if pi[x, y][3] > 0:
                po[x, y] = (40, 30, 56, 255) if pi[x, y] != OUT else (70, 58, 92, 255)
    # знак вопроса по центру
    q = [".##.", "#..#", "...#", "..#.", "..#.", "....", "..#."]
    for j, row in enumerate(q):
        for i, ch in enumerate(row):
            if ch == "#":
                po[14 + i, 12 + j] = (150, 130, 190, 255)
    return out


FISH = {
    # река
    "gudgeon": Fish("tiny", "#8C8A6E", "#E6E0C8", "#9C9478", "dots", "#5A5544", ["whiskers"]),
    "roach": Fish("torpedo", "#5D7A8C", "#E8ECEF", "#E0574A", "lateral", "#AAB8C2"),
    "chub": Fish("torpedo", "#4E5E58", "#D9D6C8", "#B86A3C", "scales", "#2E3A35"),
    "trout": Fish("torpedo", "#6E7F46", "#F3E3C6", "#8A8A50", "spots", "#C2382E"),
    "sterlet": Fish("long", "#6B6250", "#E9DFC4", "#7E7258", "dots", "#F0E6CC", ["spear"]),
    "taimen": Fish("torpedo", "#8A3A2E", "#E8D7C2", "#A0402E", "spots", "#2A1A1A", ["sparkle"], 1.12),
    # озеро
    "crucian": Fish("deep", "#B8902E", "#F2DC8A", "#C79A3A", "scales", "#8A6A20"),
    "rudd": Fish("deep", "#6F8A6A", "#E9E2C0", "#E8463C", "scales", "#56704E"),
    "perch": Fish("torpedo", "#6A8E3A", "#E6E09A", "#E8603A", "stripes", "#2E4A1E", ["spiky"]),
    "pike": Fish("long", "#4E6A3A", "#D8DCA0", "#7C8A40", "spots", "#B6C878", ["teeth"]),
    "mirror_carp": Fish("deep", "#8A7A50", "#EEDDAA", "#9A7E46", "scales", "#D8C890", [], 1.05),
    "melon_carp": Fish("deep", "#2E8A4A", "#FF5A6E", "#5FD08A", "dots", "#2A1020", ["crown", "sparkle"], 1.08),
    # болото
    "loach": Fish("eel", "#7A6A48", "#D2C49A", "#6A5A3A", "spots", "#3A2E1E", ["whiskers"]),
    "rotan": Fish("head", "#4A4A36", "#8A8462", "#3A3A2A", "spots", "#2A2A1E"),
    "tench": Fish("deep", "#4E6A2E", "#C9B85A", "#3E5524", None, None, ["mossy"]),
    "catfish": Fish("head", "#4A4438", "#A89E86", "#3C362C", "spots", "#2E2A22", ["whiskers"], 1.1),
    "snakehead": Fish("long", "#4C4A36", "#B6A880", "#3E3A2A", "patches", "#26241A", ["teeth"]),
    "mud_king": Fish("head", "#3E4A2A", "#8E9460", "#2E3A1E", "spots", "#6E8A3A", ["whiskers", "crown", "mossy", "sparkle"], 1.15),
    # океан
    "herring": Fish("slim", "#3E6E9A", "#E4EEF4", "#5C88B0", "lateral", "#B8D0E2"),
    "mackerel": Fish("slim", "#2E7A6A", "#EAF2EE", "#4A8A7A", "waves", "#1A3A40"),
    "cod": Fish("torpedo", "#8A7A5A", "#ECE2CA", "#9A8A6A", "dots", "#5A4E38", ["whiskers"]),
    "flounder": Fish("flat", "#8A7050", "#C8B088", "#7A6040", "spots", "#E8A040"),
    "tuna": Fish("torpedo", "#22406E", "#D8E0EA", "#E8C440", "lateral", "#8AA6C8", [], 1.1),
    "marlin": Fish("spear", "#1E3E7A", "#DCE6F2", "#2E5AA0", "stripes", "#6AA0E8", ["spear", "spiky", "sparkle"], 1.1),
    # тёплое море
    "clownfish": Fish("tiny", "#F07A28", "#F6A050", "#F07A28", "bands", "#FAF6F0", [], 1.15),
    "surgeonfish": Fish("disc", "#2A5ACC", "#4A80E8", "#F0D040", "patches", "#14204A"),
    "parrotfish": Fish("deep", "#3AB8A0", "#F08AB0", "#E86AA0", "scales", "#2A8878"),
    "pufferfish": Fish("round", "#E0C060", "#F4ECC0", "#D0A040", "dots", "#6A5020", ["bigeye"]),
    "lionfish": Fish("deep", "#C8463A", "#F4E2D0", "#E06A50", "lionstripes", "#FAF0E4", ["spiky"]),
    "goldfish": Fish("deep", "#FFB21E", "#FFD86A", "#FF9A1E", "scales", "#FFE89A", ["crown", "sparkle"], 0.95),
    # холодные воды
    "capelin": Fish("tiny", "#5A8A80", "#E4EEEA", "#6A9A90", "lateral", "#B0D0C8"),
    "navaga": Fish("slim", "#6A7A6E", "#E2E6DE", "#7A8A7E", "dots", "#4A564C", ["whiskers"]),
    "halibut": Fish("flat", "#5A5248", "#BEB6A6", "#4E463C", "spots", "#3A342C", [], 1.1),
    "char": Fish("torpedo", "#4A6A6A", "#F08A5A", "#F07A4A", "spots", "#F4D0B0"),
    "icefish": Fish("long", "#B8D8E8", "#EEF6FA", "#A0C4D8", "glow", "#FFFFFF", ["bigeye"]),
    "greenland_shark": Fish("shark", "#4A505A", "#8A909A", "#3E444C", "dots", "#62686F", ["sparkle"], 1.15),
    # глубины
    "hake": Fish("slim", "#7A8494", "#E2E6EC", "#8A94A4", "lateral", "#B0B8C4"),
    "grenadier": Fish("head", "#6A6070", "#A89EAE", "#5A5060", None, None, ["bigeye"]),
    "viperfish": Fish("long", "#2A2E4A", "#4A5080", "#1E2238", "glow", "#7AE0FF", ["teeth", "bigeye"]),
    "lanternfish": Fish("tiny", "#2A3A5A", "#5A7AA0", "#24324E", "glow", "#9AF0FF", ["bigeye"], 1.1),
    "anglerfish": Fish("head", "#3A2E3A", "#5A4A5A", "#2A222A", "dots", "#1A141A", ["lure", "teeth"], 1.05),
    "oarfish": Fish("eel", "#C8D0DA", "#EEF2F6", "#E8402E", "lateral", "#E8402E", ["crown", "sparkle"]),
    # джунгли
    "tetra": Fish("tiny", "#3A80C8", "#E8E0D0", "#C84040", "neon", "#4AE8FF"),
    "pacu": Fish("deep", "#4E5A5E", "#E07A4A", "#3E484C", None, None, ["teeth"]),
    "piranha": Fish("deep", "#7A8088", "#E84A3A", "#6A7078", "dots", "#C0C4C8", ["teeth"]),
    "discus": Fish("disc", "#C8582E", "#E8A040", "#3A80C8", "waves", "#3AA0E0"),
    "arapaima": Fish("long", "#4A5E4A", "#C84A3A", "#B04030", "scales", "#2E3E2E", [], 1.1),
    "arowana": Fish("long", "#2EA86A", "#C8F0D8", "#1E8A54", "scales", "#8AF0B8", ["crown", "sparkle"]),
    # пещеры
    "cavefish": Fish("tiny", "#E8C8C8", "#F6E6E6", "#E0B0B0", None, None, ["noeye"], 1.1),
    "cave_gudgeon": Fish("tiny", "#B4B0BE", "#E6E2EE", "#A09CAA", "dots", "#8A8698", ["whiskers"]),
    "dripfish": Fish("head", "#8A7A6A", "#C8BAA8", "#7A6A5A", "spots", "#5A4A3A", ["whiskers", "noeye"]),
    "crystal_fish": Fish("deep", "#9A7AE8", "#E0D4FF", "#B89AFF", "facets", None),
    "glow_eel": Fish("eel", "#2E4A3A", "#5AA070", "#2E4A3A", "glow", "#B8FF8A"),
    "coelacanth": Fish("deep", "#3A4A6A", "#6A7A9A", "#2E3A58", "spots", "#E8E8F0", ["crown", "sparkle"], 1.1),
    # вишнёвые пруды
    "bitterling": Fish("tiny", "#C89AB0", "#F4E0EA", "#E86A9A", "lateral", "#8A5AE0"),
    "medaka": Fish("tiny", "#E8C890", "#F6ECD8", "#E0B880", None, None, ["bigeye"], 0.85),
    "koi": Fish("deep", "#F4F0E8", "#FAF8F2", "#F0E8DC", "patches", "#F05A28"),
    "sakura_koi": Fish("deep", "#FAF2F4", "#FFFFFF", "#FFB0C8", "patches", "#FF7AA8"),
    "dragon_carp": Fish("deep", "#C8302A", "#FFD25A", "#E85A2A", "scales", "#FFB030", ["whiskers", "spiky"], 1.05),
    "heaven_koi": Fish("deep", "#E8F0FF", "#FFFFFF", "#9AC8FF", "patches", "#6A9AFF", ["crown", "sparkle"]),
    # грибные заводи
    "sporefin": Fish("tiny", "#9A7A8A", "#D8C8D0", "#B08AA0", "dots", "#F0E0EA"),
    "mycelium_perch": Fish("torpedo", "#7A6A80", "#C8BAC8", "#8A7A90", "stripes", "#5A4A60", ["spiky"]),
    "capfish": Fish("round", "#C8A890", "#EEDCCB", "#B89078", None, None, ["cap"]),
    "amanita_fish": Fish("deep", "#D8342E", "#F4D8C8", "#C02A26", "amanita", None, ["cap", "redcap"]),
    "mooshfin": Fish("deep", "#B8302A", "#F0E6DC", "#A82A24", "patches", "#F4ECE4", ["cap", "redcap"], 1.05),
    "leviathan": Fish("shark", "#6A4A5A", "#C8A8B8", "#5A3A4A", "amanita", None, ["cap", "redcap", "crown", "sparkle"], 1.15),
}


if __name__ == "__main__":
    import sys
    sheet = Image.new("RGBA", (12 * 72, ((len(FISH) + 11) // 12) * 72), (30, 24, 41, 255))
    for k, (name, f) in enumerate(FISH.items()):
        im = draw(f, name)
        sheet.alpha_composite(im.resize((64, 64), Image.NEAREST), ((k % 12) * 72 + 4, (k // 12) * 72 + 4))
    sheet.save(sys.argv[1] if len(sys.argv) > 1 else "/tmp/fish_sheet.png")
