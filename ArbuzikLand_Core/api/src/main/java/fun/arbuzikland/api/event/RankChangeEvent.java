package fun.arbuzikland.api.event;

import fun.arbuzikland.api.rank.RankInfo;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Ранг игрока в сети изменился (выдали, продлили на другой, истёк). Зовёт ArbuzikLand_Ranks
 * в главном потоке, уже после смены. При входе в игру не зовётся.
 */
public final class RankChangeEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final RankInfo from;
    private final RankInfo to;

    public RankChangeEvent(@NotNull Player player, @Nullable RankInfo from, @NotNull RankInfo to) {
        super(player);
        this.from = from;
        this.to = to;
    }

    public @Nullable RankInfo from() { return from; }
    public @NotNull RankInfo to() { return to; }

    /** Ранг стал выше. */
    public boolean isUpgrade() {
        return from == null || to.index() > from.index();
    }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
