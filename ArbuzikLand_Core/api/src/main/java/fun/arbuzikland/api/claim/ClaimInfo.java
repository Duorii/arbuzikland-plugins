package fun.arbuzikland.api.claim;

import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

/**
 * Приват (регион ProtectionStones/WorldGuard).
 *
 * @param world   имя мира
 * @param id      id региона WorldGuard (ps…)
 * @param name    название, которое дал хозяин; «Приват», если не давал
 * @param creator кто поставил блок привата (если известно)
 * @param owners  совладельцы (включая создателя)
 * @param members участники (могут строить)
 * @param pvp     разрешён ли PvP внутри
 * @param minX    границы по X и Z (включительно); высота не ограничена
 */
public record ClaimInfo(
        String world,
        String id,
        String name,
        @Nullable UUID creator,
        Set<UUID> owners,
        Set<UUID> members,
        boolean pvp,
        int minX, int minZ, int maxX, int maxZ
) {
    public boolean isOwner(UUID player) {
        return owners.contains(player);
    }

    /** Хозяин или участник — может строить. */
    public boolean isTrusted(UUID player) {
        return owners.contains(player) || members.contains(player);
    }
}
