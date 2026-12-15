package fun.arbuzikland.moderation.api;

import fun.arbuzikland.moderation.model.Punishment;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Бан или мут сняли досрочно или он истёк. */
public final class PunishmentRemovedEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final Punishment punishment;
    private final boolean expired;

    public PunishmentRemovedEvent(Punishment punishment, boolean expired) {
        this.punishment = punishment;
        this.expired = expired;
    }

    public Punishment punishment() {
        return punishment;
    }

    /** true — закончился срок, false — сняли командой. */
    public boolean expired() {
        return expired;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
