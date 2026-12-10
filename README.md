# Arbuzik Land — серверные плагины 🍉

Paper/Purpur 1.21.11, Java 21, Gradle.

| Плагин | Что делает |
|---|---|
| [ArbuzikLand_Hud](ArbuzikLand_Hud) | Данные для арбузного HUD и TAB в моде лаунчера (пакет `arbuzik:hud`), запасной ванильный скорборд/TAB, PvP-статистика, друзья, арбузная обёртка над ломтиками |

## Сборка

```bash
cd ArbuzikLand_Hud
gradle build                      # нужен доступ к repo.papermc.io
# или без него — API из libraries/ сервера:
gradle build -PlocalLibs=/путь/к/папке/с/jar
```

Готовый jar: `ArbuzikLand_Hud/build/libs/`. На GitHub его собирает Actions (артефакт `ArbuzikLand_Hud`).

## ArbuzikLand_Hud

Зависимости на сервере: Vault + EssentialsX (монеты), [PlayerPoints](https://modrinth.com/plugin/playerpoints) 3.3.5 (ломтики), LuckPerms (ранги, по желанию).
Русский перевод PlayerPoints: `ArbuzikLand_Hud/extras/PlayerPoints/locale/ru_RU.yml` → `plugins/PlayerPoints/locale/`, в его `config.yml` поставить `locale: ru_RU`.

Команды:
- `/ломтики` — баланс; `/ломтики передать <ник> <n>`; `/ломтики топ`
- `/ломтики дать|забрать|установить <ник> <n> [причина]` — админам и консоли (сайт через RCON); то же умеет `/points give|take|set`
- `/друзья [добавить|принять|отклонить|удалить <ник>]`
- `/худ скорборд` — спрятать/показать ванильный скорборд; `/худ перезагрузить`

Данные: `plugins/ArbuzikLand_Hud/data.db` (SQLite): PvP-статистика по дням и сезонам, друзья.
Ломтики хранит PlayerPoints (`plugins/PlayerPoints/playerpoints.db`), монеты — EssentialsX; ломтики не в мире и переживают вайп. Сезон и дата вайпа задаются в `config.yml` (`season`).

Протокол с клиентским модом: [ArbuzikLand_Hud/PROTOCOL.md](ArbuzikLand_Hud/PROTOCOL.md).
