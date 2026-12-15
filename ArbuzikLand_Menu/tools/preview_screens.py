"""Окна меню навигации так, как их соберёт плагин (тексты из config.yml по умолчанию), — для скриншот-теста
мода. Запуск: python3 tools/preview_screens.py out.json → ARBUZIK_AUCTION=out.json ./gradlew runClientGameTest"""
import json
import os
import re
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "tools"))
from preview_lib import *  # noqa: E402,F403

try:
    import yaml
except ImportError:  # pragma: no cover
    yaml = None

HERE = os.path.dirname(os.path.abspath(__file__))
CFG = os.path.join(HERE, "..", "src", "main", "resources", "config.yml")
SUBST = {"player": "Duorii", "coins": coins(12450), "slices": slices(37), "online": "14"}
RANK = ("Рыцарь", "#FFC46B")
MISSING = set()  # плагины, которых «нет на сервере» (для кнопки «Скоро»)


def mm(s):
    """Очень маленький MiniMessage: <#hex>, <gray>, <rank> и подстановки — хватает для config.yml."""
    for k, v in SUBST.items():
        s = s.replace(f"<{k}>", v)
    parts, color = [], CREAM
    for tok in re.split(r"(<[^>]+>)", s):
        if not tok:
            continue
        m = re.fullmatch(r"<(#[0-9A-Fa-f]{6}|gray|rank)>", tok)
        if m:
            if m.group(1) == "gray":
                color = "gray"
            elif m.group(1) == "rank":
                parts.append(t(RANK[0], RANK[1]))
            else:
                color = m.group(1).upper()
            continue
        parts.append(t(tok, color))
    return join(*parts) if parts else EMPTY


def buttons(section, items):
    for bid, b in section.items():
        lore = [mm(x) if x else EMPTY for x in b.get("lore", [])] + [EMPTY]
        if b.get("requires-plugin") in MISSING:
            lore.append(t("🍉 Скоро на сервере!", LAMP))
            items[str(b["slot"])] = button("menu/soon", mm(b["name"]) | {"color": DIM}, lore)
            continue
        lore.append(hint("ЛКМ", b.get("hint") or "открыть"))
        if b.get("right"):
            lore.append(hint("ПКМ", b.get("right-hint") or "второе действие"))
        items[str(b["slot"])] = button("menu/" + b.get("icon", bid), mm(b["name"]), lore)


def head(name, lore):
    return {"id": "minecraft:player_head", "count": 1,
            "components": {"minecraft:custom_name": name, "minecraft:lore": lore, "minecraft:tooltip_style": "arbuzik:auction"}}


def main_screen(cfg):
    items = {}
    p = cfg["profile"]
    items[str(p["slot"])] = head(mm(p["name"]), [mm(x) if x else EMPTY for x in p["lore"]] + [EMPTY, hint("ЛКМ", p["hint"])])
    buttons(cfg["buttons"], items)
    items["49"] = button("menu/close", t("Закрыть", BAD), [t("Меню всегда рядом: /menu", MUTED)])
    return items


def back():
    return button("menu/back", "Назад", [t("В главное меню", MUTED), EMPTY, hint("ЛКМ", "вернуться")])


def warps_screen(cfg):
    items = {}
    buttons(cfg["warps"], items)
    items["49"] = back()
    return items


def stats_screen():
    items = {"4": head(t("Duorii", LAMP), [kv("Ранг", "Рыцарь"), kv("Сейчас на сервере", "14", RIND), EMPTY,
                                            t("Статистика обнуляется с вайпом —", DIM), t("каждый сезон начинаем вместе!", DIM)])}
    tiles = [
        (19, "stat_time", "Время в игре", "14 ч 32 мин", LAMP, "Каждая минута — сочная."),
        (21, "stat_distance", "Пройдено", "38,6 км", RIND, "Пешком, вплавь, верхом и на элитрах."),
        (23, "stat_mobs", "Мобов побеждено", "412", BAD, "Ночью без тебя было бы страшнее."),
        (25, "stat_players", "Побед в PvP", "7", "#7FC8FF", "Только честные бои с включённым PvP."),
        (37, "stat_deaths", "Смертей", "3", MUTED, "Без смерти: 9 ч 5 мин"),
        (39, "stat_fish", "Рыбы поймано", "128", "#7FC8FF", "Загляни в /рыбалка — там рекорды."),
        (41, "stat_trades", "Сделок с жителями", "56", RIND, "Изумруды любят счёт."),
        (43, "stat_bred", "Животных выращено", "24", "#FF7A8C", "Фермер года, не иначе."),
    ]
    for slot, icon, name, value, color, note in tiles:
        items[str(slot)] = button("menu/" + icon, name, [SEP, t(value, color), EMPTY, t(note, MUTED)])
    items["49"] = back()
    return items


if __name__ == "__main__":
    cfg = yaml.safe_load(open(CFG, encoding="utf-8"))
    tt = cfg["titles"]
    screens = [
        {"name": "menu-main", "title": title("menu", 0, tt["main"]), "items": main_screen(cfg)},
        {"name": "menu-main-hover", "title": title("menu", 0, tt["main"]), "items": main_screen(cfg), "hover": slot_px(21)},
        {"name": "menu-main-hover-pvp", "title": title("menu", 0, tt["main"]), "items": main_screen(cfg), "hover": slot_px(29)},
        {"name": "menu-main-hover-profile", "title": title("menu", 0, tt["main"]), "items": main_screen(cfg), "hover": slot_px(4)},
        {"name": "menu-warps", "title": title("menu", 1, tt["warps"]), "items": warps_screen(cfg), "hover": slot_px(24)},
        {"name": "menu-stats", "title": title("menu", 2, tt["stats"]), "items": stats_screen(), "hover": slot_px(21)},
    ]
    MISSING.update({"ArbuzikLand_Hud"})
    screens.append({"name": "menu-main-soon", "title": title("menu", 0, tt["main"]), "items": main_screen(cfg), "hover": slot_px(33)})
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump(screens, f, ensure_ascii=False, indent=1)
    print(len(screens), "окон →", sys.argv[1])
