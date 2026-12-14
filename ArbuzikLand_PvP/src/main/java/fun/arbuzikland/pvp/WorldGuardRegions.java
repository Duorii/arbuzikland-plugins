package fun.arbuzikland.pvp;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.association.RegionAssociable;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import org.bukkit.Location;

/** Запрос флага pvp у WorldGuard. Класс грузится, только если WorldGuard стоит на сервере. */
final class WorldGuardRegions implements Regions {
    @Override
    public boolean pvpDenied(Location at) {
        RegionQuery q = WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();
        return q.queryState(BukkitAdapter.adapt(at), (RegionAssociable) null, Flags.PVP) == StateFlag.State.DENY;
    }
}
