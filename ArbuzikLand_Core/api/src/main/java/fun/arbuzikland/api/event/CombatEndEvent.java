package fun.arbuzikland.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** Игрок вышел из режима боя. Зовёт ArbuzikLand_PvP в главном потоке. */
public final class CombatEndEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();

    public enum Reason {
        /** Отсчёт закончился. */
        TIMEOUT,
        /** Игрок погиб. */
        DEATH,
        /** Вышел из игры (остаётся «тело»). */
        QUIT,
        /** Снято админом, перезагрузкой плагина и т.п. */
        OTHER
    }

    private final Reason reason;

    public CombatEndEvent(@NotNull Player player, @NotNull Reason reason) {
        super(player);
        this.reason = reason;
    }

    public @NotNull Reason reason() { return reason; }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
