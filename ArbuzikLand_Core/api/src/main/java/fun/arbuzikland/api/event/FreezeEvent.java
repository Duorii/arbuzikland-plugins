package fun.arbuzikland.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Игрока заморозили для проверки на читы или разморозили. Зовёт ArbuzikLand_Moderation в главном потоке.
 * PvP, например, снимает режим боя, а приваты не отталкивают замороженного.
 */
public final class FreezeEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final boolean frozen;

    public FreezeEvent(@NotNull Player player, boolean frozen) {
        super(player);
        this.frozen = frozen;
    }

    public boolean frozen() { return frozen; }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
