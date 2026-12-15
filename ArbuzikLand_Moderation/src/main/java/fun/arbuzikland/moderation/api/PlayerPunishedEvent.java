package fun.arbuzikland.moderation.api;

import fun.arbuzikland.moderation.model.Punishment;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Игрока только что забанили, замутили или кикнули (уже записано в базу). Для других плагинов и Core. */
public final class PlayerPunishedEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final Punishment punishment;

    public PlayerPunishedEvent(Punishment punishment) {
        this.punishment = punishment;
    }

    public Punishment punishment() {
        return punishment;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
