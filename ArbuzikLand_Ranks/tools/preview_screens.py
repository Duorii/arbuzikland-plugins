"""Окна привилегий так, как их соберёт плагин (тексты из config.yml), — для скриншот-теста мода.
Запуск: python3 tools/preview_screens.py out.json → ARBUZIK_AUCTION=out.json ./gradlew runClientGameTest"""
import json
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "tools"))
from preview_lib import *  # noqa: E402,F403

RANKS = [
    ("krestyanin", "Крестьянин", "sprout", "#9BD77A", 0, ["Все механики сервера и тема Esc-меню", "5 приватов на изумрудной руде", "2 дома"]),
    ("voin", "Воин", "sword", "#7FC8FF", 99, ["Значок-меч в чате, TAB и над головой", "Кастомный приват: изумрудный блок, в 2 раза больше",
                                             "Цвет ника на выбор: /цвет", "/hat — надеть блок на голову", "Своя походка", "3 дома"]),
    ("rycar", "Рыцарь", "shield", "#FFC46B", 189, ["Значок-щит", "Частицы за спиной", "/craft — верстак в кармане", "4 дома"]),
    ("koldun", "Колдун", "scroll", "#C08CFF", 279, ["Значок-свиток, префикс переливается", "/ec — эндер-сундук в кармане"]),
    ("charodey", "Чародей", "rune", "#FF5A6E", 499, ["Значок-руна", "Круг чар под ногами", "Свои пластинки: /music",
                                                     "/grant — подарить Воина на месяц (2 раза в месяц)", "Вход на заполненный сервер", "5 домов"]),
]


def card(k, mine):
    rid, name, glyph, color, price, perks = RANKS[k]
    lore = [SEP] + [join(t("✦ ", color), t(p, CREAM)) for p in perks]
    if k > 1:
        lore.append(join(t("✦ ", color), t("и всё, что у рангов ниже", MUTED)))
    lore.append(EMPTY)
    if price:
        lore.append(kv("Цена", f"{price} ₽ / 30 дней", COIN))
    if mine == k:
        lore.append(t("▸ Это твой ранг", RIND))
    elif mine > k:
        lore.append(t("▸ Уже входит в твой ранг", RIND))
    if price:
        lore.append(hint("ЛКМ", "продлить на сайте" if mine == k else "купить на сайте"))
    return button("ranks/emblem_" + glyph, t(name, color), lore, glint=(mine == k))


def ranks_screen(mine=1):
    items = {}
    for k in range(5):
        items[str(11 + k)] = card(k, mine)
    rid, name, glyph, color, price, perks = RANKS[mine]
    my = [kv("Ранг", name, color)]
    if mine:
        my.append(kv("Осталось", "23 д 4 ч (до 6 января, 18:30)"))
    my += [EMPTY, gray("Ранг не сгорает при вайпе:"), gray("он хранится отдельно от мира.")]
    items["29"] = button("ranks/my_rank", t("Мой ранг", color), my)
    items["31"] = button("ranks/shop", "Купить или продлить", [gray("Ранги продаются на сайте:"), t("arbuzikland.fun/donate", LAMP),
                                                                gray("Ранг придёт в игру сам за пару секунд,"), gray("повторная покупка продлевает срок."),
                                                                EMPTY, hint("ЛКМ", "получить ссылку в чат")], RIND)
    items["33"] = button("ranks/case", "Донат-кейс", [gray("Внутри — ранги на разный срок"), gray("и арбузная косметика."), EMPTY,
                                                      kv("Цена", "149 ломтиков", MELON), gray("или очки мастерства рыбалки"), EMPTY,
                                                      t("Скоро откроется!", LAMP)], LAMP)
    can_color = mine >= 1
    items["38"] = button("ranks/palette" if can_color else "ranks/palette_off", "Цвет ника",
                         [gray("Ник в чате и TAB своим цветом."), EMPTY, hint("ЛКМ", "выбрать цвет")] if can_color
                         else [gray("Доступно с ранга Воин.")], CREAM if can_color else DIM)
    can_gift = mine == 4
    items["40"] = button("ranks/gift" if can_gift else "ranks/gift_off", "Подарить Воина",
                         [gray("Подари другу ранг Воин"), gray("на 30 дней — 2 раза в месяц."), EMPTY,
                          hint("ЛКМ", "вписать ник друга") if can_gift else t("Только для ранга Чародей.", DIM)], LAMP if can_gift else DIM)
    items["42"] = button("auction/info", "Как это работает", [gray("• каждый ранг включает всё,"), gray("  что есть у рангов ниже"),
                                                              gray("• только красота и удобство —"), gray("  на выживание донат не влияет"),
                                                              gray("• срок — 30 дней, при вайпе"), gray("  ранг остаётся"),
                                                              gray("• значок ранга виден в чате,"), gray("  TAB и над головой")])
    items["49"] = button("auction/cancel", "Закрыть", [], BAD)
    return items


COLORS = [("melon", "Арбузный", "#FF5A6E", None), ("rind", "Корочка", "#5FD08A", None), ("lamp", "Лампа", "#FFC46B", None),
          ("sky", "Небо", "#7FC8FF", None), ("plum", "Слива", "#C08CFF", None), ("cream", "Сливки", "#FFF1E2", None),
          ("sunset", "Закат", "#FF5A6E", "#FFC46B"), ("mint", "Мята", "#5FD08A", "#7FC8FF")]


def colored(text, c1, c2):
    if not c2:
        return t(text, c1)
    # градиент по буквам
    def lerp(a, b, k):
        return "#" + "".join(f"{round(int(a[i:i + 2], 16) + (int(b[i:i + 2], 16) - int(a[i:i + 2], 16)) * k):02X}" for i in (1, 3, 5))
    n = max(1, len(text) - 1)
    return join(*[t(ch, lerp(c1, c2, i / n)) for i, ch in enumerate(text)])


def colors_screen(current="sunset"):
    nick = "Арбузик"
    cur = next(c for c in COLORS if c[0] == current)
    items = {"4": button("ranks/my_rank", colored(nick, cur[2], cur[3]), [gray("Так твой ник видят в чате и TAB."), kv("Цвет", cur[1])])}
    for k, (cid, name, c1, c2) in enumerate(COLORS):
        slot = [20, 21, 22, 23, 24, 29, 30, 31, 32, 33][k]
        on = cid == current
        items[str(slot)] = button("ranks/swatch_" + cid, colored(name, c1, c2),
                                  [colored(nick, c1, c2), EMPTY, t("▸ Выбран сейчас", RIND) if on else hint("ЛКМ", "выбрать")], glint=on)
    items["40"] = button("ranks/reset", "Обычный цвет", [gray("Вернуть ник как у всех."), EMPTY, hint("ЛКМ", "сбросить")])
    items["45"] = button("auction/back", "К привилегиям", [hint("ЛКМ", "вернуться")])
    return items


R = lambda text: title("ranks", 0, text)  # noqa: E731
screens = [
    {"name": "ranks-main", "title": R("Привилегии"), "items": ranks_screen(1)},
    {"name": "ranks-hover-voin", "title": R("Привилегии"), "items": ranks_screen(1), "hover": slot_px(12)},
    {"name": "ranks-hover-charodey", "title": R("Привилегии"), "items": ranks_screen(1), "hover": slot_px(15)},
    {"name": "ranks-charodey-gift", "title": R("Привилегии"), "items": ranks_screen(4), "hover": slot_px(40)},
    {"name": "ranks-new-player", "title": R("Привилегии"), "items": ranks_screen(0), "hover": slot_px(31)},
    {"name": "ranks-colors", "title": title("ranks", 1, "Цвет ника"), "items": colors_screen(), "hover": slot_px(30)},
]
json.dump(screens, open(sys.argv[1], "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print(len(screens), "окон")
