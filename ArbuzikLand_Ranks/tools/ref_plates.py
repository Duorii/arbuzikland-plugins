"""Плашки рангов и ролей, вырезанные из референса юзера (tools/ref/plates_reference.png).

Юзер (2026-12-15): «должно выглядеть точь-в-точь как на референсе», поэтому плашки берутся
прямо с картинки: каждая вырезается по рамке, фон делается прозрачным и уменьшается до
высоты строки чата. Значки для меню и чата вырезаются из левой части плашки.
"""
import os
from collections import deque

import numpy as np
from PIL import Image

REF = os.path.join(os.path.dirname(os.path.abspath(__file__)), "ref", "plates_reference.png")
PLATE_H = 36   # 9 px строки ×4
ICON_PX = 36

# где на референсе лежит каждая плашка: (столбец, строка) сетки
_ROWS = [(76, 212), (230, 370), (391, 531), (551, 693), (710, 849)]
_COLS = [(46, 563), (631, 1117), (1177, 1710)]
CELLS = {"sprout": (0, 0), "shield": (0, 1), "sword": (0, 2), "scroll": (0, 3), "rune": (0, 4),
         "youtube": (1, 1), "twitch": (1, 2), "tiktok": (1, 3),
         "admin": (2, 1), "moder": (2, 2), "helper": (2, 3)}

_cache = {}


def _ref():
    if "img" not in _cache:
        _cache["img"] = Image.open(REF).convert("RGBA")
    return _cache["img"]


def _clear_from_border(arr, color, tol):
    """Делает прозрачными пиксели цвета color, связанные с краем картинки."""
    rgb = arr[..., :3].astype(int)
    h, w = rgb.shape[:2]
    bg = np.abs(rgb - color).sum(2) < tol
    seen = np.zeros((h, w), bool)
    q = deque()
    for x in range(w):
        for y in (0, h - 1):
            if bg[y, x] and not seen[y, x]:
                seen[y, x] = True
                q.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if bg[y, x] and not seen[y, x]:
                seen[y, x] = True
                q.append((y, x))
    while q:
        y, x = q.popleft()
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            ny, nx = y + dy, x + dx
            if 0 <= ny < h and 0 <= nx < w and not seen[ny, nx] and bg[ny, nx]:
                seen[ny, nx] = True
                q.append((ny, nx))
    arr[seen, 3] = 0
    return arr


def _drop_specks(arr):
    """Убирает обрывки рамки плашки: оставляет крупнейший кусок значка и куски не меньше
    3 % от него, не касающиеся края вырезки (кристаллы, тени ноты и т. п.)."""
    op = arr[..., 3] > 0
    h, w = op.shape
    lab = np.zeros((h, w), int)
    parts = []
    for sy in range(h):
        for sx in range(w):
            if not op[sy, sx] or lab[sy, sx]:
                continue
            idx = len(parts) + 1
            lab[sy, sx] = idx
            q, area, edge = deque([(sy, sx)]), 0, False
            while q:
                y, x = q.popleft()
                area += 1
                edge |= y in (0, h - 1) or x in (0, w - 1)
                for dy in (-1, 0, 1):
                    for dx in (-1, 0, 1):
                        ny, nx = y + dy, x + dx
                        if 0 <= ny < h and 0 <= nx < w and op[ny, nx] and not lab[ny, nx]:
                            lab[ny, nx] = idx
                            q.append((ny, nx))
            parts.append((area, edge))
    if not parts:
        return arr
    big = max(range(len(parts)), key=lambda i: parts[i][0])
    for i, (area, edge) in enumerate(parts):
        if i != big and (edge or area < parts[big][0] * 0.03):
            arr[lab == i + 1, 3] = 0
    return arr


def plate_full(name):
    """Плашка в исходном размере с прозрачным фоном."""
    img = _ref()
    a = np.asarray(img.convert("RGB")).astype(int)
    bgc = a[5, 5]
    ci, ri = CELLS[name]
    (x0, x1), (y0, y1) = _COLS[ci], _ROWS[ri]
    sub = a[y0:y1 + 1, x0:x1 + 1]
    m = np.abs(sub - bgc).sum(2) > 110
    ys, xs = np.where(m.any(1))[0], np.where(m.any(0))[0]
    crop = img.crop((x0 + xs[0], y0 + ys[0], x0 + xs[-1] + 1, y0 + ys[-1] + 1))
    return Image.fromarray(_clear_from_border(np.asarray(crop).copy(), bgc, 45))


def plate(name):
    """Плашка высотой PLATE_H (картинка для шрифта arbuzik:ranks)."""
    c = plate_full(name)
    return c.resize((min(256, round(c.width * PLATE_H / c.height)), PLATE_H), Image.LANCZOS)


def icon(name, size=ICON_PX):
    """Значок из левой части плашки, без поля вокруг (где удаётся его отделить)."""
    c = plate_full(name)
    W, H = c.size
    s = int(H * 0.78)
    x0 = int(H * (0.20 if name in ("sprout", "sword", "shield", "scroll", "rune") else 0.16))
    y0 = (H - s) // 2
    sw = int(H * {"youtube": 0.92}.get(name, 0.78))  # кнопка YouTube шире, чем высота
    arr = np.asarray(c.crop((x0, y0, x0 + sw, y0 + s))).copy()
    rgb = arr[..., :3].astype(int)
    border = np.concatenate([rgb[0], rgb[-1], rgb[:, 0], rgb[:, -1]])
    tol = {"shield": 120, "rune": 95, "twitch": 110, "tiktok": 90}.get(name, 70)
    ic = Image.fromarray(_drop_specks(_clear_from_border(arr, np.median(border, axis=0), tol)))
    ic = ic.crop(ic.getbbox())
    side = max(ic.size)
    sq = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    sq.alpha_composite(ic, ((side - ic.width) // 2, (side - ic.height) // 2))
    return sq.resize((size, size), Image.LANCZOS)
