package fun.arbuzikland.claims;

import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import dev.espi.protectionstones.PSPlayer;
import dev.espi.protectionstones.PSRegion;
import fun.arbuzikland.api.ArbuzikApi;
import fun.arbuzikland.api.claim.ClaimInfo;
import fun.arbuzikland.api.claim.ClaimsApi;
import fun.arbuzikland.api.event.ClaimEnterEvent;
import fun.arbuzikland.api.event.ClaimLeaveEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** {@link ClaimsApi} поверх ProtectionStones и claims.db. Только если ядро стоит. */
final class CoreProvider implements ClaimsApi {
    private static CoreProvider instance;

    private final ArbuzikClaims plugin;
    /** В каком привате игрок был в прошлую проверку (для событий входа и выхода). */
    private final Map<UUID, ClaimInfo> where = new HashMap<>();

    private CoreProvider(ArbuzikClaims plugin) {
        this.plugin = plugin;
    }

    static void register(ArbuzikClaims plugin) {
        instance = new CoreProvider(plugin);
        ArbuzikApi.provide(ClaimsApi.class, instance, plugin);
    }

    ClaimInfo info(PSRegion r) {
        ProtectedRegion wg = r.getWGRegion();
        Set<UUID> owners = new LinkedHashSet<>(r.getOwners());
        Set<UUID> members = new LinkedHashSet<>(r.getMembers());
        return new ClaimInfo(
                r.getWorld().getName(),
                r.getId(),
                ArbuzikClaims.title(r),
                plugin.creator(r),
                Set.copyOf(owners),
                Set.copyOf(members),
                ClaimMenu.pvpAllowed(wg),
                wg.getMinimumPoint().x(), wg.getMinimumPoint().z(),
                wg.getMaximumPoint().x(), wg.getMaximumPoint().z());
    }

    @Override
    public Optional<ClaimInfo> claimAt(Location location) {
        if (location == null || location.getWorld() == null) return Optional.empty();
        PSRegion r = PSRegion.fromLocationGroupUnsafe(location);
        return r == null ? Optional.empty() : Optional.of(info(r));
    }

    @Override
    public List<ClaimInfo> claimsOf(UUID owner) {
        List<ClaimInfo> out = new ArrayList<>();
        PSPlayer ps = PSPlayer.fromUUID(owner);
        for (var world : Bukkit.getWorlds()) {
            for (PSRegion r : ps.getPSRegions(world, false)) {
                out.add(info(r));
            }
        }
        return out;
    }

    // ================================================================= вход и выход

    static void at(Player p, PSRegion region) {
        CoreProvider self = instance;
        if (self == null) return;
        UUID id = p.getUniqueId();
        ClaimInfo before = self.where.get(id);
        if (region == null) {
            if (before != null) {
                self.where.remove(id);
                Bukkit.getPluginManager().callEvent(new ClaimLeaveEvent(p, before));
            }
            return;
        }
        if (before != null && before.id().equals(region.getId()) && before.world().equals(region.getWorld().getName())) {
            return;
        }
        ClaimInfo now = self.info(region);
        self.where.put(id, now);
        Bukkit.getPluginManager().callEvent(new ClaimEnterEvent(p, now, before));
    }

    static void quit(UUID id) {
        CoreProvider self = instance;
        if (self != null) self.where.remove(id);
    }
}
