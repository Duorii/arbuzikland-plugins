package fun.arbuzikland.ranks.core;

import fun.arbuzikland.ranks.ArbuzikRanks;
import fun.arbuzikland.ranks.util.Rank;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.logging.Level;

/**
 * Связь с ArbuzikLand_Core без классов ядра в сигнатурах: нет ядра — {@link CoreProvider} не грузится,
 * методы ниже ничего не делают.
 */
public final class CoreLink {
    private static volatile boolean on;

    private CoreLink() {}

    public static void init(ArbuzikRanks plugin) {
        on = false;
        if (!Bukkit.getPluginManager().isPluginEnabled("ArbuzikLand_Core")) return;
        try {
            CoreProvider.register(plugin);
            on = true;
            plugin.getLogger().info("ArbuzikLand_Core найден: ранги и роли доступны другим плагинам.");
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "Не удалось подключиться к ArbuzikLand_Core.", t);
        }
    }

    /** Ранг игрока в сети сменился (from может быть null — неизвестен). */
    public static void rankChanged(Player p, Rank from, Rank to) {
        if (!on || to == null) return;
        try {
            CoreProvider.rankChanged(p, from, to);
        } catch (Throwable t) {
            Bukkit.getLogger().log(Level.WARNING, "[ArbuzikLand_Ranks] ошибка в RankChangeEvent", t);
        }
    }
}
