package fun.arbuzikland.api.event;

import fun.arbuzikland.api.claim.ClaimInfo;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Игрок зашёл в приват (или перешёл из одного в другой — тогда {@link #previous()} не пуст).
 * Зовёт ArbuzikLand_Claims в главном потоке, проверка раз в полсекунды.
 */
public final class ClaimEnterEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final ClaimInfo claim;
    private final ClaimInfo previous;

    public ClaimEnterEvent(@NotNull Player player, @NotNull ClaimInfo claim, @Nullable ClaimInfo previous) {
        super(player);
        this.claim = claim;
        this.previous = previous;
    }

    public @NotNull ClaimInfo claim() { return claim; }
    public @Nullable ClaimInfo previous() { return previous; }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
