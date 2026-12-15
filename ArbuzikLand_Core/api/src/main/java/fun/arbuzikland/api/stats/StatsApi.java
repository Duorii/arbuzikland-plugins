package fun.arbuzikland.api.stats;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Общая статистика игроков: счётчики и рекорды за текущий сезон и за всё время.
 * Поставщик — ArbuzikLand_Core (SQLite plugins/ArbuzikLand_Core/core.db). Запись идёт в своём потоке,
 * главный поток диск не ждёт. Значения онлайн-игроков держатся в памяти.
 */
public interface StatsApi {

    /** Текущий сезон (из config.yml ядра), например {@code "2026-12"}. */
    String season();

    /** Прибавить к счётчику (можно отрицательное). Из любого потока. */
    void add(UUID player, String key, long delta);

    /** Поднять рекорд, если {@code value} больше текущего. Из любого потока. */
    void max(UUID player, String key, long value);

    /** Значение за сезон для онлайн-игрока из памяти (не в сети — 0). */
    long cached(UUID player, String key);

    /** Значение из базы. */
    CompletableFuture<Long> load(UUID player, String key, boolean allTime);

    /** Топ по ключу. */
    CompletableFuture<List<StatEntry>> top(String key, int limit, boolean allTime);
}
