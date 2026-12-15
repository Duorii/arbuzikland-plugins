package fun.arbuzikland.exchange.util;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;
import java.util.logging.Level;

/**
 * Связь с ArbuzikLand_Core. Классов ядра здесь нет: если ядра на сервере нет, {@link CoreAccess}
 * не загружается, деньги идут напрямую через Vault/PlayerPoints, а статистика не пишется.
 * С ядром все списания и начисления попадают в его журнал и событие BalanceChangeEvent.
 */
public final class CoreLink {
    /** Подпись в журнале ядра. */
    public static final String SOURCE = "биржа";
    private static volatile boolean on;

    private CoreLink() {}

    public static void init(JavaPlugin plugin) {
        on = false;
        if (!Bukkit.getPluginManager().isPluginEnabled("ArbuzikLand_Core")) return;
        try {
            CoreAccess.touch();
            on = true;
            plugin.getLogger().info("ArbuzikLand_Core найден: деньги через общий кошелёк, статистика пишется.");
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "Не удалось подключиться к ArbuzikLand_Core — работаем без него.", t);
        }
    }

    public static boolean on() {
        return on && Bukkit.getPluginManager().isPluginEnabled("ArbuzikLand_Core");
    }

    /** Монеты идут через ядро (ядро стоит и видит Vault). */
    public static boolean coins() {
        return on() && CoreAccess.ready(false);
    }

    /** Ломтики идут через ядро (ядро стоит и видит PlayerPoints). */
    public static boolean slices() {
        return on() && CoreAccess.ready(true);
    }

    public static long balance(UUID player, boolean slices) {
        return CoreAccess.balance(player, slices);
    }

    public static boolean take(UUID player, boolean slices, long amount, String reason) {
        return CoreAccess.take(player, slices, amount, reason);
    }

    public static boolean give(UUID player, boolean slices, long amount, String reason) {
        return CoreAccess.give(player, slices, amount, reason);
    }

    /** Прибавить к счётчику статистики ядра, ключ — «exchange.что». */
    public static void stat(UUID player, String key, long delta) {
        if (on()) safe(() -> CoreAccess.stat(player, key, delta));
    }

    /** Поднять рекорд в статистике ядра. */
    public static void record(UUID player, String key, long value) {
        if (on()) safe(() -> CoreAccess.record(player, key, value));
    }

    private static void safe(Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            Bukkit.getLogger().log(Level.WARNING, "[ArbuzikLand_Exchange] статистика ядра: " + t);
        }
    }
}
