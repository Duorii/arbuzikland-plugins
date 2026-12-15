package fun.arbuzikland.claims;

import dev.espi.protectionstones.PSRegion;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.logging.Level;

/**
 * Связь с ArbuzikLand_Core без классов ядра в сигнатурах: нет ядра — {@link CoreProvider} не грузится,
 * методы ниже ничего не делают.
 */
final class CoreLink {
    private static volatile boolean on;

    private CoreLink() {}

    static void init(ArbuzikClaims plugin) {
        on = false;
        if (!Bukkit.getPluginManager().isPluginEnabled("ArbuzikLand_Core")) return;
        try {
            CoreProvider.register(plugin);
            on = true;
            plugin.getLogger().info("ArbuzikLand_Core найден: приваты доступны другим плагинам.");
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "Не удалось подключиться к ArbuzikLand_Core.", t);
        }
    }

    /** Раз в полсекунды для каждого игрока: в каком он привате (null — вне приватов). */
    static void at(Player p, PSRegion region) {
        if (!on) return;
        try {
            CoreProvider.at(p, region);
        } catch (Throwable t) {
            Bukkit.getLogger().log(Level.WARNING, "[ArbuzikLand_Claims] ошибка в событии входа в приват", t);
            on = false; // не спамить лог каждые полсекунды
        }
    }

    static void quit(UUID id) {
        if (on) CoreProvider.quit(id);
    }
}
