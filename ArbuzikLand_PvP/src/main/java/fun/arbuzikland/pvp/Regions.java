package fun.arbuzikland.pvp;

import org.bukkit.Location;

/** Мирные зоны (флаг pvp: deny у регионов WorldGuard и приватов ProtectionStones). */
public interface Regions {
    boolean pvpDenied(Location at);

    Regions NONE = at -> false;
}
