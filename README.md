# Arbuzik Land — серверные плагины 🍉

Paper/Purpur 1.21.11, Java 21, Gradle.

| Плагин | Что делает |
|---|---|
| [ArbuzikLand_Hud](ArbuzikLand_Hud) | Данные для арбузного HUD и TAB в моде лаунчера (пакет `arbuzik:hud`), запасной ванильный скорборд/TAB, донат-валюта «ломтики», PvP-статистика, друзья |

## Сборка

```bash
cd ArbuzikLand_Hud
gradle build                      # нужен доступ к repo.papermc.io
# или без него — API из libraries/ сервера:
gradle build -PlocalLibs=/путь/к/папке/с/jar
```

Готовый jar: `ArbuzikLand_Hud/build/libs/`. На GitHub его собирает Actions (артефакт `ArbuzikLand_Hud`).

## ArbuzikLand_Hud

Команды:
- `/ломтики` — баланс; `/ломтики передать <ник> <n>`; `/ломтики топ`
- `/ломтики дать|забрать|установить <ник> <n> [причина]` — админам и консоли (сайт через RCON)
- `/друзья [добавить|принять|отклонить|удалить <ник>]`
- `/худ скорборд` — спрятать/показать ванильный скорборд; `/худ перезагрузить`

Данные: `plugins/ArbuzikLand_Hud/data.db` (SQLite): ломтики и их журнал, PvP-статистика по дням и сезонам, друзья.
Ломтики хранятся вне мира и переживают вайп. Сезон и дата вайпа задаются в `config.yml` (`season`).

Протокол с клиентским модом: [ArbuzikLand_Hud/PROTOCOL.md](ArbuzikLand_Hud/PROTOCOL.md).
