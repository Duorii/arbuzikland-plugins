# ArbuzikLand_Core — общий API плагинов Арбузика 🍉

Плагины перестают «знать» друг друга напрямую. Каждый регистрирует в Bukkit **ServicesManager** то, за что
отвечает, а остальные берут через `ArbuzikApi`. Плюс общие события и единый канал к моду.

| Сервис | Интерфейс | Кто даёт |
|---|---|---|
| Ранги и роли | `RanksApi` (`RankInfo`, `RoleInfo`) | ArbuzikLand_Ranks *(подключается следующим шагом)* |
| Бой и личный PvP | `CombatApi` | ArbuzikLand_PvP |
| Приваты | `ClaimsApi` (`ClaimInfo`) | ArbuzikLand_Claims |
| Ваниш / заморозка / мут | `ModerationApi` | ArbuzikLand_Moderation *(в работе)* |
| Кошелёк: монеты + ломтики | `EconomyApi` (`Currency`) | **ядро** (поверх Vault и PlayerPoints) |
| Статистика | `StatsApi` (`Stats` — общие ключи) | **ядро** (`core.db`) |
| Мод лаунчера | `ModApi` | **ядро** (канал `arbuzik:core`) |

Нет поставщика — `ArbuzikApi.xxx()` вернёт безопасную «пустышку» (никто не в бою, денег не списать),
сервер не падает. Проверить: `ArbuzikApi.has(CombatApi.class)` или `/arbuzik статус`.

## События (`fun.arbuzikland.api.event`)

| Событие | Когда | Кто зовёт |
|---|---|---|
| `RankChangeEvent` | ранг игрока в сети изменился | Ranks |
| `CombatStartEvent` / `CombatEndEvent` (TIMEOUT, DEATH, QUIT, OTHER) | вход/выход из режима боя | PvP |
| `PvpToggleEvent` (COMMAND, PROTECTION_END, PROTECTION_REMOVED, ADMIN) | личный PvP включился/выключился | PvP |
| `ClaimEnterEvent` / `ClaimLeaveEvent` | игрок зашёл в приват / вышел | Claims |
| `BalanceChangeEvent` | монеты или ломтики изменились через `EconomyApi` | ядро |
| `StatChangeEvent` | счётчик статистики изменился (для достижений: `e.crossed(100)`) | ядро |
| `ModReadyEvent` / `ModMessageEvent` | мод игрока подключился / прислал сообщение в `arbuzik:core` | ядро |
| `PunishEvent` / `FreezeEvent` | бан, мут, кик… / заморозка на проверке | Moderation |

Все — в главном потоке, уже после изменения (отменять нечего).

## Как подключить свой плагин

1. `settings.gradle.kts`:
   ```kotlin
   includeBuild("../ArbuzikLand_Core")
   ```
2. `build.gradle.kts` → `dependencies`:
   ```kotlin
   compileOnly("fun.arbuzikland:arbuzikland-api")
   ```
3. `plugin.yml`: `softdepend: [ArbuzikLand_Core]` (или `depend`, если без ядра плагин не нужен).
4. Если плагин должен работать **и без ядра** — трогай классы `fun.arbuzikland.api.*` только из отдельного
   класса, который грузится лишь при включённом ядре. Шаблон: `CoreLink` (проверка, без типов API в
   сигнатурах) + `CoreAccess`/`CoreProvider` (вызовы API) — см. ArbuzikLand_PvP/`pvp/core`,
   ArbuzikLand_Fishing/`util/CoreLink.java`.

```java
// дать сервис
ArbuzikApi.provide(CombatApi.class, new MyCombat(), this);   // снимется сам при выключении плагина

// взять
if (ArbuzikApi.combat().inCombat(p.getUniqueId())) return;
ArbuzikApi.economy().take(p.getUniqueId(), Currency.COINS, 100, "магазин: шляпа");
ArbuzikApi.stats().add(p.getUniqueId(), Stats.FISH_CAUGHT, 1);
ArbuzikApi.mod().send(p, "toast", json);
```

Ключи статистики — `плагин.что` латиницей (`fishing.caught`). Статистика хранится за сезон (`stats.season`,
по умолчанию год-месяц) и за всё время, переживает вайп.

## Единый канал к моду `arbuzik:core`

Каждое сообщение в обе стороны: VarInt-длина + UTF-8 JSON (как у `arbuzik:hud`):

```json
{"v":1,"t":"<тип>","d":{ ... }}
```

Сервер шлёт только тем, чей мод объявил канал `arbuzik:core` (`minecraft:register`). Входящие от мода
приходят событием `ModMessageEvent` (не больше 32 КБ, тип до 64 символов; данные клиента — не доверять).
Старые каналы (`arbuzik:hud`, `arbuzik:pvp`, `arbuzik:ranks`, `arbuzik:chat`, `arbuzik:restart`) работают как
раньше; новые фичи лучше делать типами в `arbuzik:core`. Поддержку канала в моде добавим отдельным PR в
arbuzikland_launcher.

## Команды (право `arbuzik.core.admin`, по умолчанию op)

- `/arbuzik статус` — какие сервисы есть и кто их даёт, готовы ли монеты/ломтики, сколько игроков с модом
- `/arbuzik стат <ник> [всё]` — статистика игрока за сезон / за всё время
- `/arbuzik топ <ключ> [всё]` — топ-10, например `/arbuzik топ fishing.caught`
- `/arbuzik перезагрузить`

## Файлы

- `config.yml` — сезон статистики, минуты в игре, журнал денег
- `core.db` (SQLite) — `stats`, `names`, `economy_log` (каждое списание/начисление через ядро: кто, сколько, баланс после, причина)

## Сборка

```bash
cd ArbuzikLand_Core
gradle build                              # нужен jitpack.io и repo.rosewooddev.io (Vault, PlayerPoints)
gradle build -PlocalLibs=/путь/к/plugins  # или Vault.jar и PlayerPoints*.jar из папки
```

Готовый jar: `build/libs/ArbuzikLand_Core-1.0.0.jar` (API внутри). Ставится в `plugins/` рядом с остальными.
