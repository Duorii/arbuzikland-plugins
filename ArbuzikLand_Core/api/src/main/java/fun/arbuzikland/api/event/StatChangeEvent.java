package fun.arbuzikland.api.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Счётчик статистики онлайн-игрока изменился (сезонное значение). Главный поток.
 * Пригодится для достижений: «поймал 100 рыб».
 */
public final class StatChangeEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID player;
    private final String key;
    private final long before;
    private final long after;

    public StatChangeEvent(@NotNull UUID player, @NotNull String key, long before, long after) {
        this.player = player;
        this.key = key;
        this.before = before;
        this.after = after;
    }

    public @NotNull UUID player() { return player; }
    public @NotNull String key() { return key; }
    public long before() { return before; }
    public long after() { return after; }

    /** Перешагнул ли счётчик порог (было меньше, стало не меньше). */
    public boolean crossed(long threshold) {
        return before < threshold && after >= threshold;
    }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
