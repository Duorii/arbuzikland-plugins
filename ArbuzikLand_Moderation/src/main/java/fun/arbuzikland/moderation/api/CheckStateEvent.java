package fun.arbuzikland.moderation.api;

import fun.arbuzikland.moderation.model.CheckResult;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Игрока вызвали на проверку ({@link CheckResult#RUNNING}) или проверка закончилась (любой другой итог).
 * Пока идёт проверка, игрок заморожен: другие плагины (PvP, приваты, телепорты) могут его не трогать —
 * спросить можно и напрямую: {@code ArbuzikModeration.frozen(player)}.
 */
public final class CheckStateEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final Player target;
    private final CheckResult result;

    public CheckStateEvent(Player target, CheckResult result) {
        this.target = target;
        this.result = result;
    }

    public Player target() {
        return target;
    }

    public CheckResult result() {
        return result;
    }

    public boolean started() {
        return result == CheckResult.RUNNING;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
