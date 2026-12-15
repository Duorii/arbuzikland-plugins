package fun.arbuzikland.api.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Личный PvP игрока включился или выключился (уже после изменения). Зовёт ArbuzikLand_PvP
 * в главном потоке.
 */
public final class PvpToggleEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    public enum Cause {
        /** Игрок сам: /pvp on|off. */
        COMMAND,
        /** Закончилась защита новичка. */
        PROTECTION_END,
        /** Игрок досрочно снял защиту новичка. */
        PROTECTION_REMOVED,
        /** Админ. */
        ADMIN
    }

    private final UUID player;
    private final boolean enabled;
    private final Cause cause;

    public PvpToggleEvent(@NotNull UUID player, boolean enabled, @NotNull Cause cause) {
        this.player = player;
        this.enabled = enabled;
        this.cause = cause;
    }

    public @NotNull UUID player() { return player; }
    public boolean enabled() { return enabled; }
    public @NotNull Cause cause() { return cause; }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
