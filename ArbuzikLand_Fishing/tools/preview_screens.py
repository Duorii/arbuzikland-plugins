"""Описывает окна рыбалки так же, как их соберёт плагин, для скриншот-теста мода
(client-mod: FishingScreenshots, env ARBUZIK_FISHING=<этот json>). Запуск: python3 tools/preview_screens.py out.json

Это предпросмотр рисунков и раскладки: тексты повторяют плагин, но не все до буквы.
"""
import json, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import fish_art  # noqa: E402

CREAM, MUTED, DIM, LAMP, RIND, COIN, BAD, MELON = "#FFF1E2", "#B8A6CC", "#7C6C90", "#FFC46B", "#5FD08A", "#FFD35A", "#FF6B6B", "#FF5A6E"
ENCH = "#C08CFF"
RAR = {"common": ("Обычная", "#D8D0E4", 1), "uncommon": ("Необычная", "#5FD08A", 2), "rare": ("Редкая", "#5AB4FF", 3),
       "epic": ("Эпическая", "#C08CFF", 4), "legendary": ("Легендарная", "#FFC46B", 5)}
GUI_SCALE = 4
LEFT, TOP = (1920 // GUI_SCALE - 176) // 2, (1080 // GUI_SCALE - 222) // 2


def t(text, color=CREAM, **kw):
    d = {"text": text, "color": color, "italic": False}
    d.update(kw)
    return d


def kv(k, v, c=CREAM):
    return {"text": "", "italic": False, "extra": [t(k + ": ", MUTED), t(v, c)]}


def hint(m, a):
    return {"text": "", "italic": False, "extra": [t("▸ ", MELON), t(m, LAMP), t(" — " + a, MUTED)]}


E = t("")


def shift(frm, to):
    d = to - frm
    a = abs(d)
    base = 0xF001 if d < 0 else 0xF011
    s = ""
    for bit in range(8, -1, -1):
        v = 1 << bit
        while a >= v:
            s += chr(base + bit)
            a -= v
    return s


BG = {"main": 0xE020, "rod": 0xE022, "grid": 0xE024, "skills": 0xE026, "collection": 0xE028}


def title(bg, text):
    left = BG[bg]
    s = shift(0, -8) + chr(left)
    pen = -8 + 89
    s += shift(pen, pen - 1)
    pen -= 1
    s += chr(left + 1)
    pen += 89
    s += shift(pen, 13)
    return {"text": "", "italic": False, "extra": [{"text": s, "font": "arbuzik:fishing", "color": "white"}, t(text)]}


def ui(model, name, lore=(), color=CREAM, count=1):
    return {"id": "minecraft:paper", "count": count, "components": {
        "minecraft:item_model": "arbuzik:fishing/ui/" + model, "minecraft:custom_name": t(name, color),
        "minecraft:lore": list(lore), "minecraft:tooltip_style": "arbuzik:fishing"}}


def gear(key, name, lore, count=1):
    return {"id": "minecraft:paper", "count": count, "components": {
        "minecraft:item_model": "arbuzik:fishing/gear/" + key, "minecraft:custom_name": t(name),
        "minecraft:lore": lore, "minecraft:tooltip_style": "arbuzik:fishing"}}


def head(name, title_text, lore, color=LAMP):
    return {"id": "minecraft:player_head", "count": 1, "components": {
        "minecraft:custom_name": t(title_text, color), "minecraft:lore": lore,
        "minecraft:profile": {"name": name}}}


FISH_INFO = {}


def load_fish():
    import re
    txt = open(os.path.join(os.path.dirname(__file__), "../src/main/resources/fish.yml"), encoding="utf-8").read()
    cur = None
    for line in txt.splitlines():
        m = re.match(r"^  ([a-z_]+):$", line)
        if m:
            cur = m.group(1)
            FISH_INFO[cur] = {}
            continue
        m = re.match(r"^    (\w+): (.*)$", line)
        if m and cur:
            FISH_INFO[cur][m.group(1)] = m.group(2)


def fish(fid, length, weight, price, catcher="Vitalii", water="Озеро", trophy=False, count=1):
    info = FISH_INFO[fid]
    r = info["rarity"]
    rn, rc, stars = RAR[r]
    lore = [t("★" * stars + " " + rn + " рыба", rc), t(info.get("description", ""), DIM, italic=True), E,
            kv("Длина", length), kv("Вес", weight), kv("Где", water, "#7FD6C8"), kv("Поймал", catcher + ", 11.12.2026", MUTED)]
    if trophy:
        lore.append(t("✦ Трофей — крупнее почти всех сородичей", LAMP))
    lore += [E, kv("Скупщик даст", price, COIN)]
    c = {"minecraft:item_model": "arbuzik:fishing/fish/" + fid, "minecraft:custom_name": t(info["name"], rc),
         "minecraft:lore": lore, "minecraft:tooltip_style": "arbuzik:fishing_" + r}
    if trophy or r == "legendary":
        c["minecraft:enchantment_glint_override"] = True
    return {"id": "minecraft:cod", "count": count, "components": c}


def slot_px(i):
    col, row = i % 9, i // 9
    y = TOP + 18 + row * 18 + 8 if i < 54 else 0
    return [(LEFT + 8 + col * 18 + 8) * GUI_SCALE, y * GUI_SCALE]


def screen(name, bg, text, items, hover=None):
    d = {"name": name, "title": title(bg, text), "items": {str(k): v for k, v in items.items() if v}}
    if hover is not None:
        d["hover"] = slot_px(hover)
    return d


def main_screen():
    it = {
        4: head("Vitalii", "Vitalii", [kv("Уровень рыбалки", "14", RIND), t("■■■■■■■■■■■□□□□□□□□□  412 / 760", MUTED), E,
                                       kv("Поймано рыбы", "286"), kv("Общий вес", "214 кг"), kv("Легендарных", "2", LAMP),
                                       kv("Побед в турнирах", "3", LAMP), kv("Заработано", "18 420 монет", COIN)]),
        19: ui("rod", "Удочка", [t("Поплавок, леска, крючок, приманка", MUTED), t("и рыбацкие зачарования.", MUTED), E,
                                 hint("ЛКМ", "открыть (удочка в руке)"), hint("Shift + ЛКМ удочкой", "то же самое прямо у воды")]),
        21: ui("shop", "Лавка рыбака", [t("Поплавки, лески, крючки и приманка.", MUTED), E, hint("ЛКМ", "открыть")]),
        23: ui("sell", "Скупщик", [t("Продай улов за монеты. Чем тяжелее", MUTED), t("рыба, тем дороже.", MUTED), E, hint("ЛКМ", "открыть")]),
        25: ui("skills", "Навыки", [t("Удача, терпение, сила, великан, торговец.", MUTED), E, t("Свободных очков: 2", RIND), hint("ЛКМ", "открыть")], count=2),
        37: ui("collection", "Коллекция", [t("Все виды рыбы по водоёмам.", MUTED), kv("Собрано", "23 из 66", RIND), E, hint("ЛКМ", "открыть")]),
        39: ui("records", "Рекорды", [t("Лучшие рыбаки сервера.", MUTED), E, hint("ЛКМ", "открыть")]),
        41: ui("tournament", "Турнир", [kv("Следующий через", "1 ч 12 мин"), kv("Побеждает", "общий вес улова", MUTED), E, hint("ЛКМ", "таблица и призы")]),
        43: ui("help", "Как ловить", [t("1. Закинь удочку (ПКМ) и жди поклёвку."), t("2. «Клюёт!» — жми ПКМ, начнётся подсечка."),
                                     t("3. Держи ПКМ, чтобы зелёная зона шла вверх,"), t("   отпускай — она падает. Держи рыбу в зоне,"),
                                     t("   пока шкала улова сверху не заполнится."), E,
                                     t("В каждом водоёме своя рыба: река, озеро,", MUTED), t("болото, моря, джунгли, пещеры и другие.", MUTED),
                                     t("Некоторые клюют только ночью или в дождь.", MUTED)]),
        49: ui("close", "Закрыть"),
    }
    return it


def gear_lore(slot, desc, bon, extra=()):
    l = [t(slot, MUTED), t(desc, DIM, italic=True), E] + [kv(k, v, RIND) for k, v in bon] + list(extra)
    return l


def rod_screen():
    rod = {"id": "minecraft:fishing_rod", "count": 1, "components": {
        "minecraft:enchantment_glint_override": True,
        "minecraft:lore": [kv("Поплавок", "Арбузный поплавок"), kv("Леска", "Шёлковая леска"), kv("Крючок", "Золотой крючок"),
                           kv("Приманка", "Червяк ×23"), E, t("Глубинный зов II", ENCH), t("Тяжёлый улов I", ENCH), E,
                           hint("Shift + ЛКМ", "меню удочки")]}}
    it = {
        19: rod,
        21: gear("float_melon", "Поплавок: Арбузный поплавок", gear_lore("Поплавок", "Рыба плывёт посмотреть, что это за ягода.",
                                                                       [("Скорость клёва", "+20 %"), ("Удача", "+3 %")], [E, hint("ЛКМ", "снять в инвентарь")])),
        22: gear("line_silk", "Леска: Шёлковая леска", gear_lore("Леска", "Тонкая, но прочная.", [("Хватка", "+22 %")], [E, hint("ЛКМ", "снять в инвентарь")])),
        23: gear("hook_gold", "Крючок: Золотой крючок", gear_lore("Крючок", "Рыбы любят блестящее.", [("Удача", "+6 %"), ("Ширина зоны", "+14 %")], [E, hint("ЛКМ", "снять в инвентарь")])),
        24: gear("bait_worm", "Приманка: Червяк", gear_lore("Приманка · расходуется по одной за рыбу", "Иногда находится, когда копаешь траву.",
                                                          [("Скорость клёва", "+15 %")], [E, kv("Осталось", "23 шт."), hint("ЛКМ", "снять в инвентарь")]), count=23),
        25: ui("stats", "Характеристики", [t("Вместе со снастями, чарами и навыками:", MUTED), kv("Скорость клёва", "+47 %", RIND),
                                           kv("Удача", "+27 %", RIND), kv("Размер рыбы", "+9 %", RIND), kv("Ширина зоны", "+14 %", RIND),
                                           kv("Хватка", "+32 %", RIND), kv("Цена у скупщика", "+6 %", COIN), E, kv("Ты сейчас у воды", "Озеро", "#7FD6C8")]),
        37: ui("enchant", "Глубинный зов II", [t("Чаще клюёт редкая рыба"), t("+6 % удачи за уровень", MUTED)], ENCH),
        38: ui("enchant", "Тяжёлый улов I", [t("Рыба крупнее и тяжелее"), t("+5 % к размеру за уровень", MUTED)], ENCH),
        45: ui("back", "Назад"), 49: ui("help", "Как ставить снасти"), 53: ui("shop", "Лавка рыбака"),
    }
    for i in range(39, 44):
        it[i] = ui("empty_enchant", "Место для зачарования", [t("Рыбацкие книги лежат в сундуках данжей:", MUTED),
                                                             t("подземелья, шахты, затонувшие корабли,", MUTED), t("древний город, испытания и другие.", MUTED),
                                                             E, hint("ЛКМ по книге в инвентаре", "наложить")], MUTED)
    return it


SHOP = [
    ("float_cork", "Пробковый поплавок", "Поплавок", "150"), ("float_melon", "Арбузный поплавок", "Поплавок", "600"), ("float_glow", "Светящийся поплавок", "Поплавок", "1 800"),
    ("line_thread", "Нитяная леска", "Леска", "120"), ("line_silk", "Шёлковая леска", "Леска", "700"), ("line_spider", "Паутинная леска", "Леска", "2 000"), ("line_netherite", "Незеритовая леска", "Леска", None),
    ("hook_copper", "Медный крючок", "Крючок", "100"), ("hook_iron", "Железный крючок", "Крючок", "500"), ("hook_gold", "Золотой крючок", "Крючок", "1 400"), ("hook_diamond", "Алмазный крючок", "Крючок", None),
    ("bait_worm", "Червяк", "Приманка", "40"), ("bait_bread", "Хлебный мякиш", "Приманка", "30"), ("bait_grasshopper", "Кузнечик", "Приманка", "90"), ("bait_firefly", "Светлячок", "Приманка", "160"),
    ("bait_melon", "Арбузная долька", "Приманка", "220"), ("bait_shrimp", "Креветка", "Приманка", "260"), ("bait_magic", "Волшебная наживка", "Приманка", "900"),
]


def shop_screen():
    it = {}
    nxt = {"Поплавок": 0, "Леска": 9, "Крючок": 18, "Приманка": 27}
    for key, name, slot, price in SHOP:
        s = nxt[slot]
        nxt[slot] += 1
        bait = slot == "Приманка"
        lore = [t(slot, MUTED), E]
        if price is None:
            lore.append(t("Не продаётся: ищи в сундуках данжей", ENCH))
        else:
            lore += [kv("Цена за 16 шт." if bait else "Цена", price + " монет", COIN), hint("ЛКМ", "купить")]
        it[s] = gear(key, name, lore, 16 if bait else 1)
    it[45] = ui("back", "Назад")
    it[49] = ui("wallet", "Кошелёк", [kv("Монет", "12 480", COIN)], COIN)
    it[53] = ui("sell", "Скупщик")
    return it


def sell_screen():
    catch = [("crucian", "21 см", "312 г", "6 монет"), ("rudd", "24 см", "264 г", "7 монет"), ("perch", "38 см", "1,24 кг", "24 монеты"),
             ("pike", "96 см", "8,9 кг", "88 монет"), ("crucian", "18 см", "201 г", "5 монет"), ("mirror_carp", "84 см", "15,7 кг", "312 монет"),
             ("perch", "22 см", "402 г", "13 монет"), ("rudd", "29 см", "455 г", "11 монет"), ("melon_carp", "1,12 м", "26,4 кг", "1 104 монеты")]
    it = {}
    for k, (fid, L, Wt, P) in enumerate(catch):
        it[k] = fish(fid, L, Wt, P, trophy=(fid == "mirror_carp"))
    it[45] = ui("back", "Назад")
    it[49] = ui("sell_all", "Продать всё", [kv("Рыбы", "9 шт."), kv("Всего", "1 570 монет", COIN), kv("Навык «Торговец»", "+6 %", RIND), E, hint("ЛКМ", "продать весь улов")], COIN)
    it[52] = ui("wallet", "Кошелёк", [kv("Монет", "12 480", COIN)], COIN)
    it[53] = ui("shop", "Лавка рыбака")
    return it


def skills_screen():
    sk = [("skill_luck", "Удача", 4), ("skill_patience", "Терпение", 3), ("skill_strength", "Сила", 2), ("skill_giant", "Великан", 1), ("skill_trader", "Торговец", 2)]
    it = {4: head("Vitalii", "Vitalii", [kv("Уровень рыбалки", "14", RIND), E, t("Свободных очков: 1", RIND)])}
    for k, (m, n, lvl) in enumerate(sk):
        it[20 + k] = ui(m, n, [t("■" * lvl + "□" * (10 - lvl) + f"  {lvl}/10", RIND), E, hint("ЛКМ", "вложить очко")], RIND, count=lvl)
    it[45] = ui("back", "Назад")
    it[49] = ui("reset", "Сбросить навыки", [t("Вернуть все очки и раскидать заново.", MUTED), kv("Цена", "1 000 монет", COIN)])
    return it


WATERS = [("river", "Река", "#6FB7FF"), ("lake", "Озеро", "#7FD6C8"), ("swamp", "Болото", "#8DA35A"), ("ocean", "Океан", "#4F8FE8"), ("warm", "Тёплое море", "#FF9A6B")]
BYWATER = {}


def collection_screen():
    for fid, info in FISH_INFO.items():
        w = info["waters"].strip("[]")
        BYWATER.setdefault(w, []).append(fid)
    caught = {"gudgeon", "roach", "chub", "crucian", "rudd", "perch", "pike", "mirror_carp", "melon_carp", "loach", "rotan", "tench",
              "herring", "mackerel", "cod", "clownfish", "surgeonfish"}
    it = {}
    for r, (wk, wn, wc) in enumerate(WATERS):
        fl = BYWATER[wk]
        got = sum(1 for f in fl if f in caught)
        it[r * 9] = {"id": "minecraft:paper", "count": 1, "components": {"minecraft:item_model": f"arbuzik:fishing/ui/water_{wk}",
                     "minecraft:custom_name": t(wn, wc), "minecraft:lore": [kv("Поймано видов", f"{got} из {len(fl)}")],
                     "minecraft:tooltip_style": "arbuzik:fishing"}}
        for k, fid in enumerate(fl):
            info = FISH_INFO[fid]
            rn, rc, stars = RAR[info["rarity"]]
            if fid in caught:
                it[r * 9 + 1 + k] = {"id": "minecraft:paper", "count": 1, "components": {
                    "minecraft:item_model": f"arbuzik:fishing/fish/{fid}", "minecraft:custom_name": t(info["name"], rc),
                    "minecraft:lore": [t("★" * stars + " " + rn, rc), t(info.get("description", ""), DIM, italic=True), E,
                                       kv("Поймано", "7 шт."), kv("Твоя лучшая", "2,4 кг, 41 см")],
                    "minecraft:tooltip_style": f"arbuzik:fishing_{info['rarity']}"}}
            else:
                it[r * 9 + 1 + k] = {"id": "minecraft:paper", "count": 1, "components": {
                    "minecraft:item_model": f"arbuzik:fishing/fish/{fid}_unknown", "minecraft:custom_name": t("???", DIM),
                    "minecraft:lore": [t("★" * stars + " " + rn, rc), t("Ещё не поймана", DIM)], "minecraft:tooltip_style": "arbuzik:fishing"}}
        if got == len(fl):
            it[r * 9 + 8] = ui("trophy", "Водоём собран!", [], LAMP)
    it[45] = ui("back", "В меню")
    it[49] = ui("collection", "Коллекция", [kv("Собрано", "17 из 66", RIND)])
    it[53] = ui("next", "Дальше")
    return it


def records_screen():
    names = ["Vitalii", "Ontopia", "Arbuz_Kot", "Riba_Mech", "Sasha", "Tihon", "Kroshka", "Melon"]
    it = {}
    rows = [("top_level", "Лучшие рыбаки", lambda i: f"уровень {30 - i * 3}"), ("top_caught", "Больше всех поймали", lambda i: f"{900 - i * 90} рыб"),
            ("top_weight", "Самый тяжёлый улов", lambda i: f"{1200 - i * 110} кг"), ("top_wins", "Чемпионы турниров", lambda i: f"{9 - i} побед"),
            ("trophy", "Легендарные рыбаки", lambda i: f"{6 - min(i, 5)} легенд")]
    for r, (m, n, f) in enumerate(rows):
        it[r * 9] = ui(m, n, [t("…", MUTED)], LAMP)
        for i in range(8):
            it[r * 9 + 1 + i] = head(names[(i + r) % 8], f"{i + 1}. {names[(i + r) % 8]}", [t(f(i))], LAMP if i == 0 else CREAM)
    it[45] = ui("back", "В меню")
    return it


def tournament_screen():
    names = ["Vitalii", "Ontopia", "Arbuz_Kot", "Riba_Mech", "Sasha"]
    it = {0: ui("tournament", "Турнир рыбаков", [t("Идёт прямо сейчас!", RIND), kv("Осталось", "12:41")], LAMP),
          8: ui("wallet", "Призы", [kv("1-е место", "2 000 монет", COIN), kv("2-е место", "1 000 монет", COIN), kv("3-е место", "500 монет", COIN)], COIN)}
    for i, n in enumerate(names):
        it[19 + i] = head(n, f"{i + 1}. {n}", [kv("Очки", f"{14 - i * 2},3 кг"), kv("Рыб", str(9 - i), MUTED)], LAMP if i == 0 else CREAM)
    it[45] = ui("back", "В меню")
    return it


def fight_hud(zone, zw, fishpos, rarity_idx, inside):
    """Та же сборка шкалы, что в FightHud.java."""
    BAR_W, TRACK_X, TRACK_W, PIECE, FISH_W = 162, 4, 154, 2, 9
    s = ""
    pen = BAR_W + 1
    zwp = max(PIECE * 3, round(zw * TRACK_W))
    zs = max(TRACK_X, min(TRACK_X + TRACK_W - zwp, TRACK_X + round((zone - zw / 2) * TRACK_W)))
    s += shift(pen, zs)
    pen = zs
    for _ in range(zwp // PIECE):
        s += "" if inside else ""
        pen += PIECE + 1
        s += shift(pen, pen - 1)
        pen -= 1
    fx = max(TRACK_X - 2, min(TRACK_X + TRACK_W - FISH_W + 2, TRACK_X + round(fishpos * TRACK_W) - FISH_W // 2))
    s += shift(pen, fx)
    pen = fx
    s += chr(0xE010 + rarity_idx)
    pen += FISH_W + 1
    s += shift(pen, BAR_W + 1)
    return {"text": s, "font": "arbuzik:fishing", "color": "white"}


if __name__ == "__main__":
    load_fish()
    screens = [
        screen("main", "main", "Рыбалка", main_screen(), hover=19),
        screen("rod", "rod", "Удочка", rod_screen(), hover=25),
        screen("rod-hover-gear", "rod", "Удочка", rod_screen(), hover=21),
        screen("shop", "grid", "Лавка рыбака", shop_screen(), hover=1),
        screen("sell", "grid", "Скупщик", sell_screen(), hover=8),
        screen("sell-hover-rare", "grid", "Скупщик", sell_screen(), hover=3),
        screen("skills", "skills", "Навыки рыбака", skills_screen(), hover=20),
        screen("collection", "collection", "Коллекция · 1/3", collection_screen(), hover=11),
        screen("records", "collection", "Рекорды", records_screen()),
        screen("tournament", "collection", "Турнир рыбаков", tournament_screen()),
    ]
    screens.append({"name": "fight", "actionbar": fight_hud(0.42, 0.3, 0.47, 3, True),
                    "bossbar": {"text": "", "extra": [t("Ого, какая сила!", "#C08CFF"), t("  ·  держи ПКМ, чтобы поднимать зону", MUTED)]},
                    "progress": 0.62, "color": "purple"})
    screens.append({"name": "fight-miss", "actionbar": fight_hud(0.2, 0.3, 0.83, 4, False),
                    "bossbar": {"text": "", "extra": [t("Это что-то огромное!", "#FFC46B"), t("  ·  держи ПКМ, чтобы поднимать зону", MUTED)]},
                    "progress": 0.31, "color": "yellow"})
    json.dump(screens, open(sys.argv[1] if len(sys.argv) > 1 else "/tmp/fishing_screens.json", "w"), ensure_ascii=False, indent=1)
    print(len(screens), "окон")
