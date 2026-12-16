# Протокол ArbuzikLand_Hud ⇄ arbuzik-client (v1)

Кодировка как у `arbuzik:menu_state`: полезная нагрузка = VarInt длина в байтах + UTF-8 JSON.

## Как сервер узнаёт про мод
Мод регистрирует приёмник `arbuzik:hud` (ClientPlayNetworking.registerGlobalReceiver → minecraft:register).
Плагин ловит `PlayerRegisterChannelEvent` и с этого момента для игрока:
- прячет ванильный скорборд и шапку/подвал TAB;
- шлёт `arbuzik:hud` сразу и потом при изменениях (сравнение раз в секунду, шлём только если JSON поменялся).
Без мода игрок видит ванильный скорборд и TAB плагина (запасной вариант).

## `arbuzik:hud` (сервер → клиент)
```json
{
  "coins": 83385, "slices": 2500,
  "rank": "Админ", "rankColor": "#FF4D6D",
  "subscription": "", "subscriptionColor": "",
  "today":  { "kills": 3,  "deaths": 1 },
  "season": { "kills": 40, "deaths": 12 },
  "todayResetAt": 1765411200000,
  "dangerous": [ { "name": "Steve", "kills": 7 } ],
  "friends": [ { "name": "Alex", "online": true, "rank": "Модер", "rankColor": "#FFB703" } ],
  "friendRequests": [ "Notch" ],
  "players": { "Steve": { "rank": "Арбузёнок", "rankColor": "#7BD88F", "order": 0, "friend": false } },
  "wipeAt": 1767225600000,
  "season_no": 12,
  "tps": 19.9,
  "maxPlayers": 100
}
```
- Время в мс Unix. `todayResetAt` — ближайшая полночь в часовом поясе из конфига.
- `today`/`season` — убийства игроков и смерти. K/D считает клиент.
- `dangerous` — топ-5 по убийствам игроков за сегодня (пусто = «Сегодня пока тихо»).
- `players` — онлайн-игроки, `order` больше = выше в TAB.
- `tps` — TPS сервера за минуту, до десятых (не больше 20.0); `maxPlayers` — слоты сервера.
- Подписок пока нет: поля пустые, плашка не рисуется.

## `arbuzik:hud_action` (клиент → сервер)
```json
{ "action": "friend_add", "name": "Alex" }
```
`friend_add` (заявка; если встречная уже есть — сразу дружба), `friend_accept`, `friend_deny`, `friend_remove`.
Ответ: сообщение в чат и свежий `arbuzik:hud`. Не чаще 5 действий в секунду.
Команды: `/друзья`, `/друзья добавить|принять|отклонить|удалить <ник>`.
