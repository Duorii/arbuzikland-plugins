"""Окна биржи так, как их соберёт плагин, — для скриншот-теста мода.
Запуск: python3 tools/preview_screens.py out.json → ARBUZIK_AUCTION=out.json ./gradlew runClientGameTest"""
import json
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "tools"))
from preview_lib import *  # noqa: E402,F403

ORDERS = [
    # тип, автор, курс, осталось, всего, срок
    ("SELL", "Арбузик", 180, 25, 25, "11 ч 40 мин"), ("SELL", "Kotik", 185, 10, 10, "9 ч 5 мин"),
    ("SELL", "Malina", 190, 64, 100, "6 ч 12 мин"), ("BUY", "Steve228", 175, 30, 30, "11 ч 2 мин"),
    ("SELL", "_ontopia_", 195, 5, 5, "3 ч 30 мин"), ("BUY", "Шахтёр", 170, 12, 20, "8 ч 47 мин"),
    ("SELL", "Рыбак", 200, 149, 149, "10 ч"), ("BUY", "Повар", 168, 50, 50, "2 ч 15 мин"),
    ("SELL", "Мудрец", 205, 3, 3, "7 ч 55 мин"), ("BUY", "Садовник", 165, 8, 8, "5 ч 1 мин"),
    ("SELL", "Инженер", 210, 40, 40, "1 ч 20 мин"), ("BUY", "Лесоруб", 160, 99, 120, "4 ч 33 мин"),
    ("SELL", "Строитель", 215, 18, 18, "11 ч 58 мин"), ("BUY", "Лучник", 155, 2, 2, "9 ч 9 мин"),
    ("SELL", "Кузнец", 220, 7, 7, "35 мин"), ("BUY", "Алхимик", 150, 64, 64, "6 ч"),
    ("SELL", "Пасечник", 230, 11, 11, "10 ч 10 мин"), ("BUY", "Фермер", 145, 15, 15, "7 ч 40 мин"),
    ("SELL", "Торговец", 240, 77, 77, "8 ч 20 мин"), ("BUY", "Kotik", 140, 33, 33, "11 ч 11 мин"),
    ("SELL", "Steve228", 250, 6, 6, "4 ч 4 мин"), ("BUY", "Malina", 135, 21, 21, "3 ч"),
]
ME = "Арбузик"


def order_lore(kind, who, rate, left, total, when, extra):
    lore = [SEP, kv("Продавец" if kind == "SELL" else "Покупатель", who, LAMP), kv("Курс", coins(rate) + " за 1 ломтик", COIN),
            kv("В наличии" if kind == "SELL" else "Нужно ещё", slices(left), MELON)]
    if left > 1:
        lore.append(kv("За все", coins(rate * left), COIN))
    lore.append(kv("Осталось", when, MUTED))
    return lore + extra


def order(kind, who, rate, left, total, when, extra=None):
    if extra is None:
        if who == ME:
            extra = [EMPTY, t("Это твоя заявка", RIND), hint("ПКМ", "снять и вернуть всё")]
        elif kind == "SELL":
            extra = [EMPTY, hint("ЛКМ", "купить ломтики (выберешь сколько)")]
        else:
            extra = [EMPTY, hint("ЛКМ", "продать ему ломтики")]
    name = t("Продаёт " + slices(left), MELON) if kind == "SELL" else t("Покупает " + slices(left), COIN)
    return button("exchange/order_sell" if kind == "SELL" else "exchange/order_buy", name,
                  order_lore(kind, who, rate, left, total, when, extra), count=left)


def bar(items, sort=2, filt=0):
    sorts = ["Сначала новые", "Сначала старые", "Сначала дешёвые", "Сначала дорогие"]
    filters = [("Все заявки", 22), ("Продают ломтики", 11), ("Покупают ломтики", 11)]
    items["45"] = button("auction/prev_off", "Это первая страница", color=DIM)
    items["46"] = button("auction/sort", "Сортировка", [t(("▸ " if k == sort else "   ") + s, RIND if k == sort else DIM) for k, s in enumerate(sorts)]
                         + [EMPTY, hint("ЛКМ", "дальше"), hint("ПКМ", "назад")])
    items["47"] = button("auction/filter", "Показать: " + filters[filt][0],
                         [t(("▸ " if k == filt else "   ") + f"{s} ({n})", RIND if k == filt else MUTED) for k, (s, n) in enumerate(filters)]
                         + [EMPTY, hint("ЛКМ", "дальше"), hint("ПКМ", "назад")])
    items["48"] = button("auction/my", "Мои заявки", [kv("Открыто", "1 из 5"), EMPTY, hint("ЛКМ", "открыть")])
    items["49"] = button("auction/refresh", "Обновить биржу", [kv("Страница", "1 из 1"), kv("Заявок", "22"), EMPTY, hint("ЛКМ", "обновить")], RIND)
    items["50"] = button("exchange/create", "Создать заявку", [gray("Продай ломтики за монеты"), gray("или купи ломтики у игроков."),
                                                               gray("Курс за 1 ломтик ставишь сам."), EMPTY, hint("ЛКМ", "создать")], RIND)
    items["51"] = button("exchange/rate", "Курс ломтика", [kv("Продают от", coins(180), MELON), kv("Покупают до", coins(175), COIN), EMPTY,
                                                           gray("Лучшие цены среди открытых заявок.")], LAMP)
    items["52"] = button("exchange/wallet", "Твой кошелёк", [kv("Монет", "48 250", COIN), kv("Ломтиков", "312", MELON), EMPTY,
                                                              t("Как это работает:", LAMP), gray("• в заявке лежат твои ломтики или монеты,"),
                                                              gray("  их никто не потеряет"), gray("• комиссия 5 % монетами — с того,"),
                                                              gray("  кто продаёт ломтики"), gray("• заявка живёт 12 часов, потом всё"),
                                                              gray("  возвращается автору")], COIN)
    items["53"] = button("auction/next_off", "Это последняя страница", color=DIM)


def main_screen(only=None):
    items = {}
    rows = [o for o in ORDERS if only is None or o[0] == only]
    rows.sort(key=lambda o: o[2])
    for k, o in enumerate(rows):
        items[str(k)] = order(*o)
    bar(items, filt=0 if only is None else (1 if only == "SELL" else 2))
    return items


def deal_screen(qty=10):
    kind, who, rate, left, total, when = ORDERS[2]
    cost = rate * qty
    items = {"13": order(kind, who, rate, left, total, when, [EMPTY, kv("Покупаешь", slices(qty), RIND), kv("Заплатишь", coins(cost), COIN)])}
    for slot, step in ((30, 1), (29, 10), (28, 64)):
        items[str(slot)] = button(f"exchange/minus_{step}", f"−{step}", [hint("ЛКМ", f"убрать {step}")], BAD)
    for slot, step in ((32, 1), (33, 10), (34, 64)):
        items[str(slot)] = button(f"exchange/plus_{step}", f"+{step}", [hint("ЛКМ", f"добавить {step}")], RIND)
    amt = button("exchange/amount", f"{slices(qty)} = {coins(cost)}", [kv("Ломтиков", str(qty), MELON), kv("Курс", coins(rate) + " за 1", COIN),
                                                                     EMPTY, hint("ЛКМ", "вписать количество в чат")], COIN, count=qty)
    items["31"] = amt
    items["38"] = button("auction/max", "Макс", [gray("Сколько хватит монет и есть в заявке."), EMPTY, hint("ЛКМ", "выбрать")], LAMP)
    items["40"] = button("auction/confirm", "Купить за " + coins(cost), [kv("Получишь", slices(qty), MELON), kv("Заплатишь", coins(cost), COIN),
                                                                        kv("Монет останется", num(48250 - cost), MUTED), EMPTY, hint("ЛКМ", "купить")], RIND)
    items["42"] = button("auction/cancel", "Отмена", [hint("ЛКМ", "назад к бирже")], BAD)
    items["49"] = button("exchange/wallet", "Твой кошелёк", [kv("Монет", "48 250", COIN), kv("Ломтиков", "312", MELON)], COIN)
    return items


def deal_sell_screen(qty=12):
    kind, who, rate, left, total, when = ORDERS[3]
    cost = rate * qty
    fee = cost * 5 // 100
    items = {"13": order(kind, who, rate, left, total, when, [EMPTY, kv("Продаёшь", slices(qty), RIND), kv("Получишь", coins(cost - fee), COIN)])}
    for slot, step in ((30, 1), (29, 10), (28, 64)):
        items[str(slot)] = button(f"exchange/minus_{step}", f"−{step}", [hint("ЛКМ", f"убрать {step}")], BAD)
    for slot, step in ((32, 1), (33, 10), (34, 64)):
        items[str(slot)] = button(f"exchange/plus_{step}", f"+{step}", [hint("ЛКМ", f"добавить {step}")], RIND)
    items["31"] = button("exchange/amount", f"{slices(qty)} = {coins(cost - fee)}", [kv("Ломтиков", str(qty), MELON), kv("Курс", coins(rate) + " за 1", COIN),
                                                                                    kv("Комиссия 5 %", coins(fee), MUTED), EMPTY, hint("ЛКМ", "вписать количество в чат")], COIN, count=qty)
    items["38"] = button("auction/max", "Макс", [gray("Сколько у тебя ломтиков и нужно автору."), EMPTY, hint("ЛКМ", "выбрать")], LAMP)
    items["40"] = button("auction/confirm", "Продать за " + coins(cost - fee), [kv("Отдашь", slices(qty), MELON), kv("Получишь", coins(cost - fee), COIN),
                                                                              kv("Ломтиков останется", num(312 - qty), MUTED), EMPTY, hint("ЛКМ", "продать")], RIND)
    items["42"] = button("auction/cancel", "Отмена", [hint("ЛКМ", "назад к бирже")], BAD)
    items["49"] = button("exchange/wallet", "Твой кошелёк", [kv("Монет", "48 250", COIN), kv("Ломтиков", "312", MELON)], COIN)
    return items


def create_screen(sell=True, amount=20, rate=185):
    cost = amount * rate
    fee = cost * 5 // 100
    items = {}
    for slot, is_sell in ((11, True), (15, False)):
        on = sell == is_sell
        items[str(slot)] = button("exchange/type_sell" if is_sell else "exchange/type_buy", "Продаю ломтики" if is_sell else "Покупаю ломтики",
                                  [gray("Отдаёшь ломтики — получаешь монеты." if is_sell else "Отдаёшь монеты — получаешь ломтики."), EMPTY,
                                   t("▸ Выбрано", RIND) if on else hint("ЛКМ", "выбрать")],
                                  (MELON if is_sell else COIN) if on else MUTED, glint=on)
    summary = [SEP, kv("Продаёшь" if sell else "Покупаешь", slices(amount), MELON), kv("Курс", coins(rate) + " за 1", COIN)]
    summary += ([kv("Получишь, если купят всё", coins(cost - fee), COIN), kv("Комиссия 5 %", coins(fee), MUTED)] if sell
                else [kv("Отложится в заявку", coins(cost), COIN)])
    summary += [EMPTY, kv("Сейчас продают от", coins(180), MUTED), kv("Сейчас покупают до", coins(175), MUTED)]
    items["13"] = button("exchange/order_sell" if sell else "exchange/order_buy", t(("Продаю " if sell else "Покупаю ") + slices(amount), MELON if sell else COIN),
                         summary, count=amount)
    for slot, step in ((30, 1), (29, 10), (28, 100), (27, 1000)):
        items[str(slot)] = button(f"exchange/minus_{step}", f"−{num(step)} к курсу", [hint("ЛКМ", f"дешевле на {num(step)}")], BAD)
    for slot, step in ((32, 1), (33, 10), (34, 100), (35, 1000)):
        items[str(slot)] = button(f"exchange/plus_{step}", f"+{num(step)} к курсу", [hint("ЛКМ", f"дороже на {num(step)}")], RIND)
    items["31"] = button("exchange/price", f"Курс: {coins(rate)} за 1 ломтик", [gray("Сколько монет стоит один ломтик."), gray("Ставишь сам: от 1 до 1 000 000."),
                                                                               EMPTY, hint("ЛКМ", "вписать курс в чат")], COIN)
    for slot, step in ((39, 1), (38, 10), (37, 64)):
        items[str(slot)] = button(f"exchange/minus_{step}", f"−{step} ломт.", [hint("ЛКМ", f"меньше на {step}")], BAD)
    for slot, step in ((41, 1), (42, 10), (43, 64)):
        items[str(slot)] = button(f"exchange/plus_{step}", f"+{step} ломт.", [hint("ЛКМ", f"больше на {step}")], RIND)
    items["40"] = button("exchange/amount", "Количество: " + slices(amount), [gray("Сколько ломтиков выставить." if sell else "Сколько ломтиков хочешь купить."),
                                                                             gray("Их можно брать по частям."), EMPTY, hint("ЛКМ", "вписать количество в чат")], count=amount)
    items["44"] = button("auction/max", "Макс: " + (slices(312) if sell else slices(48250 // rate)), [gray("Все твои ломтики." if sell else "Сколько хватит монет по этому курсу."),
                                                                                                  EMPTY, hint("ЛКМ", "выбрать")], LAMP)
    items["45"] = button("auction/back", "К бирже", [hint("ЛКМ", "вернуться")])
    items["49"] = button("auction/confirm", "Создать заявку", [kv("Отложится", slices(amount) if sell else coins(cost), MELON if sell else COIN),
                                                               kv("Заявка живёт", "12 часов"), EMPTY, hint("ЛКМ", "выставить заявку")], RIND)
    items["53"] = button("auction/info", "Правила", [kv("Заявка живёт", "12 часов"), kv("Заявок одновременно", "до 5"),
                                                     kv("Комиссия", "5 % монетами с продавца ломтиков"), EMPTY,
                                                     gray("Пока заявка открыта, её ломтики или монеты"), gray("лежат в ней. Сняли или истёк срок —"),
                                                     gray("всё вернётся, даже если ты не в сети.")])
    return items


def my_screen():
    items = {}
    mine = [("SELL", ME, 180, 25, 40, "11 ч 40 мин"), ("BUY", ME, 160, 30, 30, "6 ч 2 мин")]
    for k, o in enumerate(mine):
        kind, who, rate, left, total, when = o
        extra = []
        if total > left:
            extra.append(kv("Уже продано", slices(total - left), RIND))
        extra += [EMPTY, hint("ЛКМ", "снять и вернуть " + (slices(left) if kind == "SELL" else coins(rate * left)))]
        items[str(k)] = order(kind, who, rate, left, total, when, extra)
    items["45"] = button("auction/prev_off", "Это первая страница", color=DIM)
    items["47"] = button("auction/info", "Сводка", [kv("Заявок", "2 из 5"), kv("Лежит ломтиков", "25", MELON), kv("Лежит монет", "4 800", COIN)])
    items["49"] = button("auction/back", "К бирже", [hint("ЛКМ", "вернуться")])
    items["51"] = button("exchange/create", "Создать заявку", [hint("ЛКМ", "создать")], RIND)
    items["53"] = button("auction/next_off", "Это последняя страница", color=DIM)
    return items


def empty_screen():
    items = {"22": button("auction/empty", "Заявок пока нет", [gray("Стань первым на бирже сезона!"), hint("Кнопка «Создать заявку»", "продать или купить")], LAMP)}
    bar(items)
    return items


G = lambda text: title("exchange", 0, text)  # noqa: E731
screens = [
    {"name": "main", "title": G("Биржа ломтиков"), "items": main_screen()},
    {"name": "main-hover-sell", "title": G("Биржа ломтиков"), "items": main_screen(), "hover": slot_px(0)},
    {"name": "main-hover-buy", "title": G("Биржа ломтиков"), "items": main_screen(), "hover": slot_px(1)},
    {"name": "main-hover-wallet", "title": G("Биржа ломтиков"), "items": main_screen(), "hover": slot_px(52)},
    {"name": "deal-buy", "title": title("exchange", 1, "Покупка ломтиков"), "items": deal_screen(), "hover": slot_px(40)},
    {"name": "deal-sell", "title": title("exchange", 1, "Продажа ломтиков"), "items": deal_sell_screen(), "hover": slot_px(13)},
    {"name": "create-sell", "title": title("exchange", 2, "Новая заявка"), "items": create_screen(), "hover": slot_px(13)},
    {"name": "create-buy", "title": title("exchange", 2, "Новая заявка"), "items": create_screen(False, 50, 170), "hover": slot_px(15)},
    {"name": "my", "title": G("Мои заявки"), "items": my_screen(), "hover": slot_px(0)},
    {"name": "empty", "title": G("Биржа ломтиков"), "items": empty_screen()},
]
json.dump(screens, open(sys.argv[1], "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print(len(screens), "окон")
