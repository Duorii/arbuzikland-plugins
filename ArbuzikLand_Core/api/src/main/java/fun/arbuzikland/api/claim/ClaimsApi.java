package fun.arbuzikland.api.claim;

import org.bukkit.Location;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Приваты. Поставщик — ArbuzikLand_Claims. Только из главного потока.
 */
public interface ClaimsApi {

    /** Приват в этой точке. */
    Optional<ClaimInfo> claimAt(Location location);

    /** Приваты, где игрок — совладелец. */
    List<ClaimInfo> claimsOf(UUID owner);

    /** Может ли игрок строить в этой точке (вне приватов — да). */
    default boolean canBuild(UUID player, Location location) {
        return claimAt(location).map(c -> c.isTrusted(player)).orElse(true);
    }
}
