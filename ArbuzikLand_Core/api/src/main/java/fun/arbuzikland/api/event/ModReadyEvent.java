package fun.arbuzikland.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Мод игрока объявил первый канал arbuzik:* — с этого момента ему можно слать пакеты.
 * Один раз за вход. Главный поток.
 */
public final class ModReadyEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();

    public ModReadyEvent(@NotNull Player player) {
        super(player);
    }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
