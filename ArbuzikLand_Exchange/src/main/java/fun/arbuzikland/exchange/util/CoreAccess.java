package fun.arbuzikland.exchange.util;

import fun.arbuzikland.api.ArbuzikApi;
import fun.arbuzikland.api.economy.Currency;

import java.util.UUID;

/** Прямые вызовы API ядра. Загружается, только когда ArbuzikLand_Core включён (см. {@link CoreLink}). */
final class CoreAccess {
    private CoreAccess() {}

    /** Проверка, что классы API видны. */
    static void touch() {
        if (ArbuzikApi.VERSION < 1) throw new IllegalStateException("старое ядро");
    }

    private static Currency cur(boolean slices) {
        return slices ? Currency.SLICES : Currency.COINS;
    }

    static boolean ready(boolean slices) {
        return ArbuzikApi.economy().ready(cur(slices));
    }

    static long balance(UUID player, boolean slices) {
        return ArbuzikApi.economy().balance(player, cur(slices));
    }

    static boolean take(UUID player, boolean slices, long amount, String reason) {
        return ArbuzikApi.economy().take(player, cur(slices), amount, reason);
    }

    static boolean give(UUID player, boolean slices, long amount, String reason) {
        return ArbuzikApi.economy().give(player, cur(slices), amount, reason);
    }

    static void stat(UUID player, String key, long delta) {
        ArbuzikApi.stats().add(player, key, delta);
    }

    static void record(UUID player, String key, long value) {
        ArbuzikApi.stats().max(player, key, value);
    }
}
