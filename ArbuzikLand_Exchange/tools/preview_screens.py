"""Описывает окна биржи так же, как их соберёт плагин, для скриншот-теста мода
(client-mod: ExchangeScreenshots, env ARBUZIK_EXCHANGE=<этот json>). Запуск: python3 tools/preview_screens.py out.json"""
import json, sys

CREAM, MUTED, DIM, LAMP, RIND, COIN, BAD, MELON, SLICE = "#FFF1E2", "#B8A6CC", "#7C6C90", "#FFC46B", "#5FD08A", "#FFD35A", "#FF6B6B", "#FF5A6E", "#FF7A8C"
GUI_SCALE = 4
LEFT, TOP = (1920 // GUI_SCALE - 176) // 2, (1080 // GUI_SCALE - 222) // 2
FEE = 5
COINS_BAL, SLICES_BAL = 48_250, 340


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
GRAY = "gray"


def num(n):
    return f"{n:,}".replace(",", " ")


def plural(n, one, few, many):
    a, b = abs(n) % 100, abs(n) % 10
    return many if 10 < a < 20 else one if b == 1 else few if 2 <= b <= 4 else many


def coins(n):
    return f"{num(n)} {plural(n, 'монета', 'монеты', 'монет')}"


def slices(n):
    return f"{num(n)} {plural(n, 'ломтик', 'ломтика', 'ломтиков')}"


def rate(r):
    return "1 ломтик = " + coins(r)


def fee(total):
    return min(total, int(total * FEE / 100 + 0.5))


def button(model, name, lore=(), color=CREAM, count=1, glint=False):
    c = {"minecraft:item_model": "arbuzik:exchange/" + model, "minecraft:custom_name": t(name, color),
         "minecraft:lore": list(lore), "minecraft:tooltip_style": "arbuzik:exchange"}
    if count > 1:
        c["minecraft:max_stack_size"] = 99
    if glint:
        c["minecraft:enchantment_glint_override"] = True
    return {"id": "minecraft:paper", "count": max(1, min(99, count)), "components": c}


# (сторона, игрок, курс, всего, осталось, срок)
ORDERS = [
    ("SELL", "Арбузик", 1250, 40, 40, "11 ч 42 мин"), ("BUY", "Kotik", 1180, 25, 25, "11 ч 10 мин"),
    ("SELL", "Malina", 1300, 120, 96, "9 ч 3 мин"), ("SELL", "_ontopia_", 1220, 15, 15, "10 ч 55 мин"),
    ("BUY", "Рыбак", 1150, 60, 41, "8 ч 20 мин"), ("SELL", "Steve228", 1400, 10, 10, "7 ч 45 мин"),
    ("BUY", "Шахтёр", 1100, 200, 200, "11 ч 58 мин"), ("SELL", "Садовник", 1275, 33, 33, "6 ч 30 мин"),
    ("BUY", "Мудрец", 1200, 12, 12, "5 ч 12 мин"), ("SELL", "Торговец", 1260, 300, 284, "4 ч 50 мин"),
    ("BUY", "Повар", 1050, 80, 80, "4 ч 2 мин"), ("SELL", "Лесоруб", 1350, 5, 5, "3 ч 41 мин"),
    ("BUY", "Инженер", 1190, 45, 30, "3 ч 5 мин"), ("SELL", "Алхимик", 1240, 64, 64, "2 ч 33 мин"),
    ("BUY", "Строитель", 1000, 150, 150, "1 ч 59 мин"), ("SELL", "Лучник", 1500, 8, 8, "1 ч 12 мин"),
    ("BUY", "Кузнец", 1170, 20, 20, "48 мин"), ("SELL", "Пасечник", 1230, 50, 22, "31 мин"),
    ("SELL", "Фермер", 1290, 70, 70, "11 ч 20 мин"), ("BUY", "Malina", 1160, 35, 35, "10 ч 1 мин"),
    ("SELL", "Kotik", 1320, 18, 18, "9 ч 40 мин"), ("BUY", "_ontopia_", 1210, 90, 90, "9 ч 10 мин"),
    ("SELL", "Рыбак", 1280, 42, 42, "8 ч 5 мин"),
]
ME = "Арбузик"


def info(o):
    side, who, r, amount, rem, left = o
    l = [SEP, kv("Продавец" if side == "SELL" else "Покупатель", who, LAMP), kv("Курс", rate(r), COIN),
         kv("В наличии" if side == "SELL" else "Нужно ещё", slices(rem), SLICE)]
    if rem < amount:
        l.append(kv("Уже прошло", f"{num(amount - rem)} из {num(amount)}", MUTED))
    l += [kv("За всё", coins(r * rem), COIN), kv("Осталось", left, MUTED)]
    return l


def order(o, extra=None, glint=False):
    side, who, r, amount, rem, left = o
    mine = who == ME
    model = ("order_sell" if side == "SELL" else "order_buy") + ("_mine" if mine else "")
    verb = ("Продаю ломтики" if mine else "Продаёт ломтики") if side == "SELL" else ("Покупаю ломтики" if mine else "Покупает ломтики")
    lore = info(o) + [EMPTY]
    if extra is not None:
        lore += extra
    elif mine:
        lore += [t("Это твоя заявка", RIND), hint("ПКМ", "снять и вернуть остаток")]
    else:
        lore += [hint("ЛКМ", "купить ломтики" if side == "SELL" else "продать ломтики")]
    return button(model, f"{verb}: {num(rem)} шт.", lore, SLICE if side == "SELL" else COIN, count=rem, glint=glint)


def title(bg, text):
    l, r = {"grid": ("", ""), "deal": ("", ""), "create": ("", "")}[bg]
    return {"text": "", "italic": False, "extra": [
        {"text": "" + l + "" + r + "", "font": "arbuzik:exchange", "color": "white"},
        t(text, CREAM)]}


def slot_px(i):
    x = LEFT + 8 + (i % 9) * 18 + 8
    y = TOP + 18 + (i // 9) * 18 + 8
    return [x * GUI_SCALE, y * GUI_SCALE]


def wallet(how=True):
    lore = [kv("Монет", num(COINS_BAL), COIN), kv("Ломтиков", num(SLICES_BAL), SLICE)]
    if how:
        lore += [EMPTY, t("Как это работает:", LAMP), t("• игроки сами ставят курс за 1 ломтик", GRAY),
                 t("• ломтики или монеты заявки лежат у биржи,", GRAY), t("  обмануть никто не сможет", GRAY),
                 t("• комиссия 5% — с монет продавца ломтиков", GRAY), t("• заявка висит до 12 ч, потом остаток вернётся", GRAY),
                 t("• выплата придёт, даже если ты не в сети", GRAY)]
    return button("wallet", "Твой кошелёк", lore, COIN)


def rate_button():
    trades = [(20, 1250, "2 мин назад"), (64, 1240, "15 мин назад"), (5, 1300, "40 мин назад"), (12, 1200, "1 ч назад"), (33, 1260, "3 ч назад")]
    lore = [kv("Дешевле всего продают", coins(1220), COIN), kv("Дороже всего покупают", coins(1210), COIN),
            kv("Последняя сделка", coins(1250), CREAM), kv("Средний курс за сутки", coins(1247), CREAM),
            kv("Ломтиков за сутки", "1 284 (57 сделок)", SLICE), EMPTY, t("Последние сделки:", LAMP)]
    for a, r, ago in trades:
        lore.append({"text": "", "italic": False, "extra": [t(f" {num(a)} шт. ", SLICE), t(f"по {num(r)}", COIN), t("  " + ago, DIM)]})
    lore += [EMPTY, t("Курс — монет за 1 ломтик.", GRAY)]
    return button("rate", "Курс ломтика", lore, LAMP)


def grid_bar(items, cat="SELL", total=None):
    sorts = ["Сначала новые", "Сначала старые", "Курс: дешевле", "Курс: дороже", "Больше ломтиков", "Скоро закончатся"]
    sells = sum(1 for o in ORDERS if o[0] == "SELL")
    buys = len(ORDERS) - sells
    total = (sells if cat == "SELL" else buys) if total is None else total
    items["45"] = button("prev_off", "Это первая страница", color=DIM)
    items["46"] = button("sort", "Сортировка", [t(("▸ " if k == 0 else "   ") + s, RIND if k == 0 else DIM) for k, s in enumerate(sorts)] + [EMPTY, hint("ЛКМ", "дальше"), hint("ПКМ", "назад")])
    cats = [("SELL", "Ломтики", sells, "продают ломтики за монеты", SLICE), ("BUY", "Монеты", buys, "продают монеты за ломтики", COIN)]
    lore = []
    for side, name, n, about, col in cats:
        lore.append(t(("▸ " if side == cat else "   ") + f"{name} ({n})", col if side == cat else MUTED))
        lore.append(t("     " + about, DIM))
    lore += [EMPTY, t("Ломтики — тут покупаешь ломтики за монеты.", GRAY), t("Монеты — тут продаёшь ломтики за монеты.", GRAY), EMPTY, hint("ЛКМ", "переключить")]
    cur = "Ломтики" if cat == "SELL" else "Монеты"
    items["47"] = button("cat_slices" if cat == "SELL" else "cat_coins", "Категория: " + cur, lore, SLICE if cat == "SELL" else COIN)
    items["48"] = button("my", "Мои заявки", [kv("Активных", "1 из 5"), EMPTY, hint("ЛКМ", "открыть")])
    items["49"] = button("refresh", "Обновить биржу", [kv("Страница", "1 из 1"), kv("Заявок", str(total)), EMPTY, hint("ЛКМ", "обновить")], RIND)
    items["50"] = rate_button()
    items["51"] = button("create", "Создать заявку", [t("Продай свои ломтики за монеты", GRAY), t("или купи ломтики у других игроков.", GRAY), t("Курс за 1 ломтик ставишь сам.", GRAY), EMPTY, kv("Можно создать ещё", "4"), hint("ЛКМ", "открыть")], RIND)
    items["52"] = wallet()
    items["53"] = button("next_off", "Это последняя страница", color=DIM)


def main_screen(cat="SELL"):
    items = {str(k): order(o) for k, o in enumerate([o for o in ORDERS if o[0] == cat])}
    grid_bar(items, cat)
    return items


def deal_screen(o, qty):
    side, who, r, amount, rem, left = o
    buying = side == "SELL"
    total = r * qty
    f = fee(total)
    items = {}
    extra = [kv("Покупаешь" if buying else "Продаёшь", slices(qty), SLICE),
             kv("К оплате", coins(total), COIN) if buying else kv("Получишь", coins(total - f), COIN)]
    items["13"] = order(o, extra=extra, glint=True)
    for slot, step in ((30, 1), (29, 10), (28, 64)):
        items[str(slot)] = button(f"minus_{step}", f"−{step} шт.", [hint("ЛКМ", f"убрать {step}")], BAD)
    for slot, step in ((32, 1), (33, 10), (34, 64)):
        items[str(slot)] = button(f"plus_{step}", f"+{step} шт.", [hint("ЛКМ", f"добавить {step}")], RIND)
    tl = [kv("Ломтиков", num(qty), SLICE), kv("Курс", rate(r), COIN)]
    if not buying:
        tl += [kv("Комиссия 5%", "−" + coins(f), BAD), kv("На руки", coins(total - f), COIN)]
    tl += [EMPTY, hint("ЛКМ", "вписать количество в чат")]
    items["31"] = button("coin", ("К оплате: " if buying else "Сумма: ") + coins(total), tl, COIN)
    mx = min(rem, COINS_BAL // r) if buying else min(rem, SLICES_BAL)
    items["38"] = button("max", "Макс: " + slices(mx), [t("Сколько хватит монет" if buying else "Сколько есть ломтиков", GRAY), t("и сколько осталось в заявке.", GRAY), EMPTY, hint("ЛКМ", "выбрать")], LAMP)
    if buying:
        lore = [kv("Получишь", slices(qty), SLICE), kv("Заплатишь", coins(total), COIN), kv("Останется монет", num(COINS_BAL - total), MUTED)]
    else:
        lore = [kv("Отдашь", slices(qty), SLICE), kv("Получишь", coins(total - f), COIN), kv("Комиссия биржи", coins(f), MUTED)]
    lore += [EMPTY, hint("ЛКМ", "купить" if buying else "продать")]
    items["40"] = button("confirm", ("Купить " if buying else "Продать ") + slices(qty), lore, RIND)
    items["42"] = button("cancel", "Отмена", [hint("ЛКМ", "назад к бирже")], BAD)
    items["49"] = wallet(False)
    return items


def create_screen(side="SELL", r=1240, amount=50):
    selling = side == "SELL"
    total = r * amount
    f = fee(total)
    items = {}
    s_on, b_on = selling, not selling
    items["11"] = button("side_sell", "Продаю ломтики", [t("Отдаёшь свои ломтики,", GRAY), t("получаешь монеты от покупателей.", GRAY), kv("У тебя ломтиков", num(SLICES_BAL), SLICE), EMPTY,
                                                           t("▸ Выбрано", RIND) if s_on else hint("ЛКМ", "выбрать")], SLICE if s_on else DIM, glint=s_on)
    items["15"] = button("side_buy", "Покупаю ломтики", [t("Откладываешь монеты,", GRAY), t("получаешь ломтики от продавцов.", GRAY), kv("У тебя монет", num(COINS_BAL), COIN), EMPTY,
                                                          t("▸ Выбрано", RIND) if b_on else hint("ЛКМ", "выбрать")], COIN if b_on else DIM, glint=b_on)
    pv = [SEP, kv("Курс", rate(r), COIN), kv("Количество", slices(amount), SLICE), kv("Сумма", coins(total), COIN)]
    if selling:
        pv += [kv("Получишь, если всё купят", coins(total - f), COIN), kv("Комиссия 5%", coins(f), MUTED), kv("Ломтики уйдут на биржу", slices(amount), SLICE)]
    else:
        pv += [kv("Монеты уйдут на биржу", coins(total), COIN), kv("Получишь", slices(amount), SLICE)]
    pv += [kv("Висит", "до 12 ч", MUTED), EMPTY, kv("Дешевле всех продают по", "1 220", LAMP) if selling else kv("Дороже всех покупают по", "1 210", LAMP)]
    items["13"] = button("order_sell_mine" if selling else "order_buy_mine", ("Продаю ломтики: " if selling else "Покупаю ломтики: ") + f"{num(amount)} шт.", pv,
                         SLICE if selling else COIN, count=amount, glint=True)
    for slot, step, lab in ((21, 1, "1"), (20, 10, "10"), (19, 100, "100"), (18, 1000, "1 000")):
        items[str(slot)] = button(f"minus_{step}", f"−{lab} к курсу", [hint("ЛКМ", f"дешевле на {lab}"), hint("Shift+ЛКМ", f"дешевле на {num(step * 10)}")], BAD)
    for slot, step, lab in ((23, 1, "1"), (24, 10, "10"), (25, 100, "100"), (26, 1000, "1 000")):
        items[str(slot)] = button(f"plus_{step}", f"+{lab} к курсу", [hint("ЛКМ", f"дороже на {lab}"), hint("Shift+ЛКМ", f"дороже на {num(step * 10)}")], RIND)
    items["22"] = button("coin", "Курс: " + coins(r), [t("Сколько монет за 1 ломтик.", GRAY), kv("Можно", "1 – 1 000 000", MUTED), EMPTY, hint("ЛКМ", "вписать курс в чат")], COIN)
    for slot, step in ((30, 1), (29, 10), (28, 64)):
        items[str(slot)] = button(f"minus_{step}", f"−{step} шт.", [hint("ЛКМ", f"меньше на {step}")], BAD)
    for slot, step in ((32, 1), (33, 10), (34, 64)):
        items[str(slot)] = button(f"plus_{step}", f"+{step} шт.", [hint("ЛКМ", f"больше на {step}")], RIND)
    items["31"] = button("slices", "Количество: " + slices(amount), [t("Сколько ломтиков продаёшь." if selling else "Сколько ломтиков хочешь купить.", GRAY), t("Брать можно частями.", GRAY), EMPTY, hint("ЛКМ", "вписать количество в чат")], SLICE, count=amount)
    items["27"] = button("rate", "Курс по рынку", [t("Поставить курс как у лучшей", GRAY), t("заявки на бирже сейчас.", GRAY), kv("Это", coins(1220 if selling else 1210), COIN), EMPTY, hint("ЛКМ", "поставить")], LAMP)
    mx = SLICES_BAL if selling else COINS_BAL // r
    items["35"] = button("max", "Макс: " + slices(mx), [t("Все твои ломтики" if selling else "Сколько хватит монет по этому курсу", GRAY), t("(до 10 000 за заявку).", GRAY), EMPTY, hint("ЛКМ", "выбрать")], LAMP)
    ok = (SLICES_BAL >= amount) if selling else (COINS_BAL >= total)
    lore = [kv("Заявка", "продаю ломтики" if selling else "покупаю ломтики"), kv("Курс", rate(r), COIN), kv("Количество", slices(amount), SLICE),
            kv("Уйдёт на биржу", slices(amount), SLICE) if selling else kv("Уйдёт на биржу", coins(total), COIN), EMPTY]
    lore.append(hint("ЛКМ", "выставить заявку") if ok else t("Не хватает " + coins(total - COINS_BAL), BAD))
    items["40"] = button("confirm" if ok else "confirm_off", "Выставить заявку" if ok else "Пока нельзя выставить", lore, RIND if ok else BAD)
    items["45"] = button("back", "К бирже", [hint("ЛКМ", "вернуться")])
    items["49"] = wallet(False)
    items["53"] = button("info", "Правила биржи", [kv("Заявка висит", "до 12 ч"), kv("Заявок одновременно", "до 5"), kv("Комиссия", "5% с монет продавца ломтиков"), EMPTY,
                                                   t("Ломтики или монеты заявки сразу", GRAY), t("лежат у биржи — так сделка честная.", GRAY), t("Сняли заявку или вышел срок —", GRAY), t("остаток вернётся, даже если ты не в сети.", GRAY)])
    return items


def my_screen():
    mine = [("SELL", ME, 1250, 40, 40, "11 ч 42 мин"), ("BUY", ME, 1190, 30, 18, "6 ч 15 мин")]
    items = {}
    for k, o in enumerate(mine):
        back = kv("Вернётся при снятии", slices(o[4]), SLICE) if o[0] == "SELL" else kv("Вернётся при снятии", coins(o[2] * o[4]), COIN)
        items[str(k)] = order(o, extra=[back, hint("ЛКМ", "снять заявку")])
    items["45"] = button("prev_off", "Это первая страница", color=DIM)
    items["47"] = button("info", "Сводка", [kv("Заявок", "2 из 5"), kv("Ломтиков у биржи", "40", SLICE), kv("Монет у биржи", num(1190 * 18), COIN), EMPTY,
                                            t("Если всё пройдёт, получишь:", LAMP), kv("Монет", num(50000 - 2500) + " (после комиссии)", COIN), kv("Ломтиков", "18", SLICE)])
    items["49"] = button("back", "К бирже", [hint("ЛКМ", "вернуться")])
    items["51"] = button("create", "Создать заявку", [hint("ЛКМ", "открыть")], RIND)
    items["52"] = wallet(False)
    items["53"] = button("next_off", "Это последняя страница", color=DIM)
    return items


def empty_screen():
    items = {"22": button("empty", "Монеты сейчас никто не продаёт", [t("Загляни в «Ломтики» — там можно купить ломтики.", GRAY), hint("Кнопка «Создать заявку»", "стань первым")], LAMP)}
    grid_bar(items, "BUY", total=0)
    return items


T_S, T_C = title("grid", "Биржа · Ломтики"), title("grid", "Биржа · Монеты")
screens = [
    {"name": "main", "title": T_S, "items": main_screen("SELL")},
    {"name": "main-hover-sell", "title": T_S, "items": main_screen("SELL"), "hover": slot_px(1)},
    {"name": "main-coins", "title": T_C, "items": main_screen("BUY")},
    {"name": "main-coins-hover", "title": T_C, "items": main_screen("BUY"), "hover": slot_px(2)},
    {"name": "main-hover-category", "title": T_S, "items": main_screen("SELL"), "hover": slot_px(47)},
    {"name": "main-hover-rate", "title": T_S, "items": main_screen("SELL"), "hover": slot_px(50)},
    {"name": "deal-buy", "title": title("deal", "Покупка ломтиков"), "items": deal_screen(ORDERS[2], 20), "hover": slot_px(40)},
    {"name": "deal-sell", "title": title("deal", "Продажа ломтиков"), "items": deal_screen(ORDERS[4], 30), "hover": slot_px(31)},
    {"name": "create-sell", "title": title("create", "Новая заявка"), "items": create_screen("SELL", 1240, 50), "hover": slot_px(13)},
    {"name": "create-buy", "title": title("create", "Новая заявка"), "items": create_screen("BUY", 1200, 30), "hover": slot_px(40)},
    {"name": "my", "title": title("grid", "Мои заявки"), "items": my_screen(), "hover": slot_px(1)},
    {"name": "empty", "title": T_C, "items": empty_screen()},
]
json.dump(screens, open(sys.argv[1], "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print(len(screens), "окон")
