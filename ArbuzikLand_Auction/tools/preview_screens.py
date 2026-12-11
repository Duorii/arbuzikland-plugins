"""Описывает окна аукциона так же, как их соберёт плагин, для скриншот-теста мода
(client-mod: AuctionScreenshots, env ARBUZIK_AUCTION=<этот json>). Запуск: python3 tools/preview_screens.py out.json"""
import json, sys

CREAM, MUTED, DIM, LAMP, RIND, COIN, BAD, MELON = "#FFF1E2", "#B8A6CC", "#7C6C90", "#FFC46B", "#5FD08A", "#FFD35A", "#FF6B6B", "#FF5A6E"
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


SEP = t(" " * 30, DIM, strikethrough=True)
EMPTY = t("")


def button(model, name, lore=(), color=CREAM, count=1, glint=False):
    c = {"minecraft:item_model": "arbuzik:auction/" + model, "minecraft:custom_name": t(name, color),
         "minecraft:lore": list(lore), "minecraft:tooltip_style": "arbuzik:auction"}
    if glint:
        c["minecraft:enchantment_glint_override"] = True
    return {"id": "minecraft:paper", "count": count, "components": c}


WHOLE = {"golden_apple", "shulker_box", "name_tag", "hopper"}


def lot(item, count, seller, price, amount, left, own=False, extra=None):
    whole = item in WHOLE
    lore = [SEP, kv("Продавец", seller, LAMP), kv("Цена за всё" if amount > 1 else "Цена", coins(price * amount), COIN), kv("В наличии", f"{amount} шт.")]
    if amount > 1:
        lore.append(t("Продаётся только целиком", LAMP) if whole else kv("За 1 шт.", coins(price), COIN))
    lore.append(kv("Осталось", left, MUTED))
    lore += extra if extra is not None else ([EMPTY, t("Это твой лот", RIND), hint("ПКМ", "снять с продажи")] if own
                                             else [EMPTY, hint("ЛКМ", "купить (выберешь сколько)"), hint("Shift+ПКМ", "купить весь лот сразу")])
    d = {"id": "minecraft:" + item, "count": count, "components": {"minecraft:lore": lore, "minecraft:tooltip_style": "arbuzik:auction"}}
    return d


def num(n):
    return f"{n:,}".replace(",", " ")


def coins(n):
    a = n % 100
    b = n % 10
    w = "монет" if 10 < a < 20 else "монета" if b == 1 else "монеты" if 2 <= b <= 4 else "монет"
    return f"{num(n)} {w}"


def title(bg, text):
    l, r = {"grid": ("\ue000", "\ue001"), "buy": ("\ue002", "\ue003"), }[bg]
    return {"text": "", "italic": False, "extra": [
        {"text": "\uf001" + l + "\uf000" + r + "\uf002\uf003", "font": "arbuzik:auction", "color": "white"},
        t(text, CREAM)]}


def slot_px(i):
    x = LEFT + 8 + (i % 9) * 18 + 8
    y = TOP + 18 + (i // 9) * 18 + 8
    return [x * GUI_SCALE, y * GUI_SCALE]


LOTS = [
    ("diamond", 16, "Арбузик", 120, 23, "1 д 4 ч"), ("netherite_sword", 1, "_ontopia_", 4500, 1, "2 д 0 ч"),
    ("melon_slice", 64, "Kotik", 2, 320, "17 ч 5 мин"), ("elytra", 1, "Steve228", 15000, 1, "1 д 22 ч"),
    ("golden_apple", 8, "Malina", 350, 8, "9 ч 40 мин"), ("oak_log", 64, "Лесоруб", 3, 512, "1 д 1 ч"),
    ("enchanted_book", 1, "Мудрец", 900, 2, "5 ч 12 мин"), ("shulker_box", 1, "Арбузик", 2500, 1, "1 д 9 ч"),
    ("ender_pearl", 16, "Kotik", 40, 48, "21 ч"), ("iron_ingot", 64, "Шахтёр", 15, 128, "3 ч 30 мин"),
    ("totem_of_undying", 1, "Malina", 6000, 1, "1 д 15 ч"), ("cooked_beef", 64, "Повар", 4, 64, "12 ч"),
    ("emerald", 32, "Торговец", 60, 32, "2 д 0 ч"), ("experience_bottle", 64, "Мудрец", 25, 64, "6 ч"),
    ("cherry_sapling", 12, "Садовник", 30, 12, "1 д 3 ч"), ("trident", 1, "Рыбак", 8000, 1, "11 ч"),
    ("blaze_rod", 24, "Steve228", 70, 24, "19 ч"), ("glow_berries", 64, "Садовник", 5, 200, "1 д 6 ч"),
    ("diamond_pickaxe", 1, "Шахтёр", 1800, 1, "2 ч 10 мин"), ("lapis_lazuli", 64, "Шахтёр", 6, 96, "1 д"),
    ("cake", 1, "Повар", 150, 3, "8 ч"), ("name_tag", 4, "Kotik", 200, 4, "1 д 12 ч"),
    ("slime_ball", 32, "Malina", 18, 32, "14 ч"), ("saddle", 1, "Рыбак", 400, 1, "1 д 20 ч"),
    ("copper_ingot", 64, "_ontopia_", 2, 640, "23 ч"), ("pumpkin_pie", 16, "Повар", 20, 16, "4 ч"),
    ("spyglass", 1, "Арбузик", 250, 1, "1 д 2 ч"), ("honey_bottle", 16, "Пасечник", 35, 16, "18 ч"),
    ("redstone", 64, "Инженер", 3, 256, "1 д 5 ч"), ("piston", 16, "Инженер", 45, 16, "20 ч"),
    ("observer", 8, "Инженер", 60, 8, "1 д"), ("bricks", 64, "Строитель", 8, 192, "2 д 0 ч"),
    ("quartz_block", 64, "Строитель", 12, 64, "13 ч"), ("glass", 64, "Строитель", 2, 320, "7 ч"),
    ("oak_sapling", 16, "Садовник", 10, 16, "1 д 4 ч"), ("wheat_seeds", 64, "Фермер", 1, 128, "22 ч"),
    ("splash_potion", 1, "Алхимик", 300, 3, "15 ч"), ("bow", 1, "Лучник", 600, 1, "1 д 8 ч"),
    ("arrow", 64, "Лучник", 2, 256, "10 ч"), ("diamond_helmet", 1, "Кузнец", 2200, 1, "1 д 1 ч"),
    ("iron_boots", 1, "Кузнец", 300, 2, "16 ч"), ("bread", 64, "Повар", 3, 128, "6 ч"),
    ("gold_ingot", 64, "Шахтёр", 20, 96, "1 д 2 ч"), ("amethyst_shard", 32, "Шахтёр", 12, 32, "19 ч"),
    ("hopper", 4, "Инженер", 120, 4, "2 ч 45 мин"),
]


SELL_HINT = button("sell", "Как продать", [t("Возьми предмет в руку и напиши:", "gray"), t("/ah sell <цена>", LAMP), t("  — цена за всё, что в руке;", "gray"), t("    покупают и по частям", "gray"),
                                        t("/ah sell <цена> full", LAMP), t("  — купить можно только всё сразу", "gray"), EMPTY, t("Лот висит 48 часов.", "gray"), hint("ЛКМ", "подставить команду в чат")], RIND)


def grid_bar(items):
    sorts = ["Сначала новые", "Сначала дешёвые", "Сначала дорогие", "Скоро закончатся", "Сначала старые"]
    cats = [("Все товары", 61), ("Оружие", 5), ("Инструменты", 6), ("Броня", 3), ("Зелья", 2), ("Еда", 8), ("Ресурсы и руды", 15), ("Редстоун", 4), ("Растения и ферма", 6), ("Блоки", 7), ("Остальное", 3)]
    items["45"] = button("prev_off", "Это первая страница", color=DIM)
    items["46"] = button("sort", "Сортировка", [t(("▸ " if k == 0 else "   ") + s, RIND if k == 0 else DIM) for k, s in enumerate(sorts)] + [EMPTY, hint("ЛКМ", "дальше"), hint("ПКМ", "назад")])
    items["47"] = button("filter", "Категория: Все товары", [t(("▸ " if k == 0 else "   ") + s + f" ({n})", RIND if k == 0 else (MUTED if n else DIM)) for k, (s, n) in enumerate(cats)] + [EMPTY, hint("ЛКМ", "дальше"), hint("ПКМ", "назад")])
    items["48"] = button("my", "Мои товары", [kv("На продаже", "2 из 12"), EMPTY, hint("ЛКМ", "открыть")])
    items["49"] = button("refresh", "Обновить аукцион", [kv("Страница", "1 из 2"), kv("Лотов", "61"), EMPTY, hint("ЛКМ", "обновить")], RIND)
    items["50"] = button("expired_full", "Просроченные", [t("Тебя ждут предметы: 2", LAMP), t("Не купили вовремя или ты их снял", "gray"), EMPTY, hint("ЛКМ", "открыть")], glint=True)
    items["51"] = SELL_HINT
    items["52"] = button("wallet", "Твой кошелёк", [kv("Монет", "12 480", COIN), EMPTY, t("Как это работает:", LAMP), t("• продавец ставит цену за весь лот,", "gray"), t("  покупатель берёт сколько нужно", "gray"), t("• лот «целиком» — только всё сразу", "gray"), t("• не продалось — заберёшь в «Просроченных»", "gray"), t("• монеты приходят, даже если ты не в сети", "gray")], COIN)
    items["53"] = button("next", "Дальше", [kv("Страница", "2 из 2"), hint("ЛКМ", "листать"), hint("Shift+ЛКМ", "в конец")])


def main_screen():
    items = {}
    for k, (it, c, s, p, a, left) in enumerate(LOTS):
        items[str(k)] = lot(it, c, s, p, a, left, own=(s == "Арбузик"))
    grid_bar(items)
    return items


def buy_screen(qty=16):
    it, c, s, p, a, left = LOTS[0]
    total = p * qty
    items = {"13": lot(it, qty, s, p, a, left, extra=[EMPTY, kv("Берёшь", f"{qty} шт.", RIND), kv("К оплате", coins(total), COIN)])}
    for slot, step in ((30, 1), (29, 10), (28, 64)):
        items[str(slot)] = button(f"minus_{step}", f"−{step} шт.", [hint("ЛКМ", f"убрать {step}")], BAD)
    for slot, step in ((32, 1), (33, 10), (34, 64)):
        items[str(slot)] = button(f"plus_{step}", f"+{step} шт.", [hint("ЛКМ", f"добавить {step}")], RIND)
    items["31"] = button("coin", "Итого: " + coins(total), [kv("Количество", f"{qty} шт."), kv("За 1 шт.", coins(p), COIN)], COIN)
    items["38"] = button("max", "Макс: 23 шт.", [t("Сколько хватит денег, места", "gray"), t("в инвентаре и товара у продавца.", "gray"), EMPTY, hint("ЛКМ", "выбрать")], LAMP)
    items["40"] = button("confirm", "Купить за " + coins(total), [kv("Товар", f"{qty} шт."), kv("Цена", coins(total), COIN), kv("Останется", coins(12480 - total), MUTED), EMPTY, hint("ЛКМ", "купить")], RIND)
    items["42"] = button("cancel", "Отмена", [hint("ЛКМ", "назад к аукциону")], BAD)
    items["49"] = button("wallet", "Твой кошелёк", [kv("Монет", "12 480", COIN)], COIN)
    return items


def buy_whole_screen():
    it, c, s, p, a, left = LOTS[4]
    total = p * a
    items = {"13": lot(it, a, s, p, a, left, extra=[EMPTY, kv("Берёшь", f"{a} шт.", RIND), kv("К оплате", coins(total), COIN)])}
    items["31"] = button("coin", "Итого: " + coins(total), [kv("Количество", f"{a} шт."), t("Лот продаётся только целиком", LAMP)], COIN)
    items["40"] = button("confirm", "Купить за " + coins(total), [kv("Товар", f"{a} шт."), kv("Цена", coins(total), COIN), kv("Останется", coins(12480 - total), MUTED), EMPTY, hint("ЛКМ", "купить")], RIND)
    items["42"] = button("cancel", "Отмена", [hint("ЛКМ", "назад к аукциону")], BAD)
    items["49"] = button("wallet", "Твой кошелёк", [kv("Монет", "12 480", COIN)], COIN)
    return items


def sell_screen(picked=True):
    items = {}
    if picked:
        items["13"] = {"id": "minecraft:melon_slice", "count": 48, "components": {"minecraft:tooltip_style": "arbuzik:auction", "minecraft:lore": [
            SEP, kv("Выставляешь", "48 шт.", RIND), kv("Есть у тебя", "48 шт."), kv("Сейчас продают от", coins(2), COIN), EMPTY, hint("ЛКМ", "убрать выбор")]}}
    else:
        items["13"] = button("pick", "Выбери предмет", [t("Нажми на предмет в своём", "gray"), t("инвентаре внизу — он появится здесь.", "gray")], LAMP)
    for slot, step in ((30, 1), (29, 10), (28, 100), (27, 1000)):
        items[str(slot)] = button(f"minus_{step}", f"−{num(step)} к цене", [hint("ЛКМ", f"дешевле на {num(step)}")], BAD)
    for slot, step in ((32, 1), (33, 10), (34, 100), (35, 1000)):
        items[str(slot)] = button(f"plus_{step}", f"+{num(step)} к цене", [hint("ЛКМ", f"дороже на {num(step)}")], RIND)
    items["31"] = button("coin", "Цена: " + coins(3), [kv("Цена за 1 шт.", coins(3), COIN), kv("За всё", coins(144), COIN), EMPTY, hint("ЛКМ", "вписать цену в чат")], COIN)
    for slot, step in ((39, 1), (38, 10), (37, 64)):
        items[str(slot)] = button(f"minus_{step}", f"−{step} шт.", [hint("ЛКМ", f"меньше на {step}")], BAD)
    for slot, step in ((41, 1), (42, 10), (43, 64)):
        items[str(slot)] = button(f"plus_{step}", f"+{step} шт.", [hint("ЛКМ", f"больше на {step}")], RIND)
    amt = button("amount", "Количество: 48 шт.", [t("Сколько штук выставить одним лотом.", "gray"), t("Покупатели смогут брать частями.", "gray"), EMPTY, hint("ЛКМ", "вписать количество в чат")])
    amt["count"] = 48 if picked else 1
    items["40"] = amt
    items["44"] = button("max", "Макс: всё, что есть", [t("Выставить все такие предметы", "gray"), t("из инвентаря (до 2 304 шт.).", "gray"), EMPTY, hint("ЛКМ", "выбрать")], LAMP)
    items["45"] = button("back", "К аукциону", [hint("ЛКМ", "вернуться")])
    items["49"] = button("confirm" if picked else "confirm_off", "Выставить",
                         [kv("Товар", "48 шт."), kv("Цена за 1 шт.", coins(3), COIN), kv("Получишь за всё", coins(144), COIN), EMPTY, hint("ЛКМ", "выставить на аукцион")] if picked else [t("Сначала выбери предмет внизу.", "gray")],
                         RIND if picked else DIM)
    items["53"] = button("info", "Правила", [kv("Лот висит", "48 часов"), kv("Лотов одновременно", "до 12"), kv("Налог с продажи", "нет"), EMPTY, t("Не купили вовремя — предмет вернётся", "gray"), t("в «Просроченные», ничего не пропадёт.", "gray")])
    return items


def my_screen():
    items = {}
    mine = [l for l in LOTS if l[2] == "Арбузик"]
    for k, (it, c, s, p, a, left) in enumerate(mine):
        items[str(k)] = lot(it, c, s, p, a, left, extra=[EMPTY, hint("ЛКМ", "снять с продажи")])
    items["45"] = button("prev_off", "Это первая страница", color=DIM)
    items["47"] = button("info", "Сводка", [kv("Лотов", "3 из 12"), kv("Если продастся всё", coins(5510), COIN), kv("Страница", "1 из 1")])
    items["49"] = button("back", "К аукциону", [hint("ЛКМ", "вернуться")])
    items["51"] = SELL_HINT
    items["53"] = button("next_off", "Это последняя страница", color=DIM)
    return items


def storage_screen():
    items = {
        "0": {"id": "minecraft:pumpkin_pie", "count": 16, "components": {"minecraft:tooltip_style": "arbuzik:auction", "minecraft:lore": [SEP, kv("Почему здесь", "Не купили вовремя", LAMP), kv("Количество", "16 шт."), EMPTY, hint("ЛКМ", "забрать в инвентарь")]}},
        "1": {"id": "minecraft:bow", "count": 1, "components": {"minecraft:tooltip_style": "arbuzik:auction", "minecraft:lore": [SEP, kv("Почему здесь", "Ты снял с продажи", LAMP), kv("Количество", "1 шт."), EMPTY, hint("ЛКМ", "забрать в инвентарь")]}},
    }
    items["45"] = button("prev_off", "Это первая страница", color=DIM)
    items["47"] = button("info", "Что это за место?", [t("Сюда попадают лоты, которые не купили", "gray"), t("за отведённое время, и снятые с продажи.", "gray"), t("Они лежат здесь до вайпа сезона.", "gray")])
    items["49"] = button("back", "К аукциону", [hint("ЛКМ", "вернуться")])
    items["51"] = button("claim_all", "Забрать всё", [t("Сколько влезет в инвентарь.", "gray"), EMPTY, hint("ЛКМ", "забрать")], RIND)
    items["53"] = button("next_off", "Это последняя страница", color=DIM)
    return items


def empty_screen():
    items = {"22": button("empty", "Прилавок пока пуст", [t("Стань первым продавцом сезона!", "gray"), hint("Кнопка «Продать»", "выставить товар")], LAMP)}
    grid_bar(items)
    items["53"] = button("next_off", "Это последняя страница", color=DIM)
    return items


screens = [
    {"name": "main", "title": title("grid", "Аукцион"), "items": main_screen()},
    {"name": "main-hover-lot", "title": title("grid", "Аукцион"), "items": main_screen(), "hover": slot_px(0)},
    {"name": "main-hover-category", "title": title("grid", "Аукцион"), "items": main_screen(), "hover": slot_px(47)},
    {"name": "main-hover-whole", "title": title("grid", "Аукцион"), "items": main_screen(), "hover": slot_px(4)},
    {"name": "main-hover-sell", "title": title("grid", "Аукцион"), "items": main_screen(), "hover": slot_px(51)},
    {"name": "buy", "title": title("buy", "Покупка"), "items": buy_screen()},
    {"name": "buy-hover", "title": title("buy", "Покупка"), "items": buy_screen(), "hover": slot_px(40)},
    {"name": "buy-whole", "title": title("buy", "Покупка"), "items": buy_whole_screen(), "hover": slot_px(13)},
    {"name": "my", "title": title("grid", "Мои товары"), "items": my_screen()},
    {"name": "expired", "title": title("grid", "Просроченные"), "items": storage_screen(), "hover": slot_px(0)},
    {"name": "empty", "title": title("grid", "Аукцион"), "items": empty_screen()},
]
json.dump(screens, open(sys.argv[1], "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print(len(screens), "окон")
