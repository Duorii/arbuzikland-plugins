package fun.arbuzikland.api.event;

import fun.arbuzikland.api.claim.ClaimInfo;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** Игрок вышел из привата на ничейную землю. Зовёт ArbuzikLand_Claims в главном потоке. */
public final class ClaimLeaveEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final ClaimInfo claim;

    public ClaimLeaveEvent(@NotNull Player player, @NotNull ClaimInfo claim) {
        super(player);
        this.claim = claim;
    }

    public @NotNull ClaimInfo claim() { return claim; }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
