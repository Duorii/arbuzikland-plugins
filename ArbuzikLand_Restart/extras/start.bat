@echo off
chcp 65001 >nul
title Arbuzik Land - localhost
:loop
java -Xms2G -Xmx4G -jar purpur.jar --nogui
echo.
echo Сервер остановлен. Запуск снова через 5 секунд (закрой окно, чтобы выключить совсем)...
timeout /t 5 /nobreak >nul
goto loop
