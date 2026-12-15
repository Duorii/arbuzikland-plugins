package fun.arbuzikland.moderation.model;

import fun.arbuzikland.moderation.config.PunishType;
import fun.arbuzikland.moderation.util.Durations;

import java.util.UUID;

/**
 * Одно наказание (бан, мут или кик). Номер {@code id} видит игрок — по нему он пишет апелляцию.
 *
 * @param expiresAt когда закончится; {@link Durations#PERMANENT} — навсегда; у кика = createdAt
 * @param removedAt когда сняли досрочно (0 — не снимали)
 */
public record Punishment(
        long id,
        PunishType type,
        UUID target,
        String targetName,
        String ruleId,
        String reason,
        String note,
        UUID staff,
        String staffName,
        long createdAt,
        long expiresAt,
        long removedAt,
        String removedBy,
        String removedReason) {

    public boolean permanent() {
        return expiresAt == Durations.PERMANENT;
    }

    /** Действует ли сейчас. */
    public boolean active(long now) {
        if (removedAt > 0 || type == PunishType.KICK) {
            return false;
        }
        return permanent() || expiresAt > now;
    }

    public long duration() {
        return permanent() ? Durations.PERMANENT : expiresAt - createdAt;
    }

    public long left(long now) {
        return permanent() ? Long.MAX_VALUE : Math.max(0, expiresAt - now);
    }

    public Punishment removed(long at, String by, String why) {
        return new Punishment(id, type, target, targetName, ruleId, reason, note, staff, staffName, createdAt, expiresAt,
                at, by, why);
    }
}
