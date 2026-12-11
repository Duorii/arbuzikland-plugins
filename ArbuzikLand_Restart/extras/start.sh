#!/usr/bin/env bash
# Сервер сам поднимается после плановой перезагрузки (ArbuzikLand_Restart, method: stop).
# Чтобы выключить совсем — Ctrl+C во время паузы между запусками.
cd "$(dirname "$0")"
while true; do
  java -Xms2G -Xmx4G -jar purpur.jar --nogui
  echo "Сервер остановлен. Запуск снова через 5 секунд (Ctrl+C — выключить совсем)..."
  sleep 5
done
