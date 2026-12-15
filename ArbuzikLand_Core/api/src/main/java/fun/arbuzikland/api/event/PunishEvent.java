package fun.arbuzikland.api.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Игрока наказали (уже после наказания). Зовёт ArbuzikLand_Moderation в главном потоке.
 * Например, аукцион может снять лоты забаненного, а чат — скрыть его последние сообщения.
 */
public final class PunishEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    public enum Type { BAN, MUTE, KICK, WARN, UNBAN, UNMUTE }

    private final UUID player;
    private final String playerName;
    private final Type type;
    private final String reason;
    private final long durationMs;
    private final String staff;

    /** @param durationMs 0 — навсегда (или неприменимо: кик, предупреждение) */
    public PunishEvent(@NotNull UUID player, @NotNull String playerName, @NotNull Type type,
                       @NotNull String reason, long durationMs, @Nullable String staff) {
        this.player = player;
        this.playerName = playerName;
        this.type = type;
        this.reason = reason;
        this.durationMs = durationMs;
        this.staff = staff;
    }

    public @NotNull UUID player() { return player; }
    public @NotNull String playerName() { return playerName; }
    public @NotNull Type type() { return type; }
    /** Пункт правил или свободный текст. */
    public @NotNull String reason() { return reason; }
    public long durationMs() { return durationMs; }
    /** Ник модератора; null — консоль или автоматика. */
    public @Nullable String staff() { return staff; }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
