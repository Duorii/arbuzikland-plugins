package fun.arbuzikland.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Игрок вошёл в режим боя (не зовётся, когда бой просто продлевается новым ударом).
 * Зовёт ArbuzikLand_PvP в главном потоке. Хороший момент закрыть меню аукциона или биржи.
 */
public final class CombatStartEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player opponent;
    private final long durationMs;

    public CombatStartEvent(@NotNull Player player, @NotNull Player opponent, long durationMs) {
        super(player);
        this.opponent = opponent;
        this.durationMs = durationMs;
    }

    public @NotNull Player opponent() { return opponent; }
    public long durationMs() { return durationMs; }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
