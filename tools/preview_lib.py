"""Общие кусочки для описаний окон в скриншот-тест мода (client-mod: AuctionScreenshots,
env ARBUZIK_AUCTION=<json>). Повторяют тексты и цвета плагинов: Text.kv, Text.hint, Items.button."""

CREAM, MUTED, DIM, LAMP, RIND, COIN, BAD, MELON = "#FFF1E2", "#B8A6CC", "#7C6C90", "#FFC46B", "#5FD08A", "#FFD35A", "#FF6B6B", "#FF5A6E"
GUI_SCALE = 4
LEFT, TOP = (1920 // GUI_SCALE - 176) // 2, (1080 // GUI_SCALE - 222) // 2


def t(text, color=CREAM, **kw):
    d = {"text": text, "color": color, "italic": False}
    d.update(kw)
    return d


def join(*parts):
    return {"text": "", "italic": False, "extra": list(parts)}


def kv(k, v, c=CREAM):
    return join(t(k + ": ", MUTED), t(v, c))


def hint(m, a):
    return join(t("▸ ", MELON), t(m, LAMP), t(" — " + a, MUTED))


def gray(s):
    return t(s, "gray")


SEP = t(" " * 30, DIM, strikethrough=True)
EMPTY = t("")


def button(model, name, lore=(), color=CREAM, count=1, glint=False):
    c = {"minecraft:item_model": "arbuzik:" + model, "minecraft:custom_name": name if isinstance(name, dict) else t(name, color),
         "minecraft:lore": list(lore), "minecraft:tooltip_style": "arbuzik:auction"}
    if count > 64:
        c["minecraft:max_stack_size"] = 99
    if glint:
        c["minecraft:enchantment_glint_override"] = True
    return {"id": "minecraft:paper", "count": min(count, 99), "components": c}


def num(n):
    return f"{n:,}".replace(",", " ")


def plural(n, one, few, many):
    a = abs(n) % 100
    b = a % 10
    if 10 < a < 20:
        return many
    if b == 1:
        return one
    if 2 <= b <= 4:
        return few
    return many


def coins(n):
    return f"{num(n)} {plural(n, 'монета', 'монеты', 'монет')}"


def slices(n):
    return f"{num(n)} {plural(n, 'ломтик', 'ломтика', 'ломтиков')}"


def title(font, index, text):
    l, r = chr(0xE000 + index * 2), chr(0xE001 + index * 2)
    return join({"text": "" + l + "" + r + "", "font": "arbuzik:" + font, "color": "white"},
                t(text, CREAM))


def slot_px(i):
    x = LEFT + 8 + (i % 9) * 18 + 8
    y = TOP + 18 + (i // 9) * 18 + 8
    return [x * GUI_SCALE, y * GUI_SCALE]
