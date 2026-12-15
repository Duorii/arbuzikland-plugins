package fun.arbuzikland.pvp.core;

import fun.arbuzikland.pvp.ArbuzikPvP;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.logging.Level;

/**
 * Связь с ArbuzikLand_Core. Здесь нет ни одного класса ядра в сигнатурах: если ядра на сервере нет,
 * {@link CoreProvider} просто не загружается, а все методы ниже молча ничего не делают.
 */
public final class CoreLink {
    private static volatile boolean on;

    private CoreLink() {}

    /** В onEnable: если ядро стоит — регистрируем {@code CombatApi}. */
    public static void init(ArbuzikPvP plugin) {
        on = false;
        if (!Bukkit.getPluginManager().isPluginEnabled("ArbuzikLand_Core")) {
            plugin.getLogger().info("ArbuzikLand_Core не найден — PvP работает сам по себе.");
            return;
        }
        try {
            CoreProvider.register(plugin);
            on = true;
            plugin.getLogger().info("ArbuzikLand_Core найден: бой и PvP доступны другим плагинам.");
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "Не удалось подключиться к ArbuzikLand_Core — PvP работает сам по себе.", t);
        }
    }

    public static void combatStart(Player p, Player opponent, long durationMs) {
        if (on) safe(() -> CoreProvider.combatStart(p, opponent, durationMs));
    }

    /** reason: TIMEOUT, DEATH, QUIT, OTHER. */
    public static void combatEnd(Player p, String reason) {
        if (on) safe(() -> CoreProvider.combatEnd(p, reason));
    }

    /** cause: COMMAND, PROTECTION_END, PROTECTION_REMOVED, ADMIN. */
    public static void pvpToggled(UUID player, boolean enabled, String cause) {
        if (on) safe(() -> CoreProvider.pvpToggled(player, enabled, cause));
    }

    public static void kill(UUID killer, UUID victim) {
        if (on) safe(() -> CoreProvider.kill(killer, victim));
    }

    private static void safe(Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            Bukkit.getLogger().log(Level.WARNING, "[ArbuzikLand_PvP] ошибка в обработчике события ядра", t);
        }
    }
}
