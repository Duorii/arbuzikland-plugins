package fun.arbuzikland.api.event;

import com.google.gson.JsonObject;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Мод прислал сообщение в единый канал {@code arbuzik:core}: {@code {"t":"<тип>","d":{...}}}.
 * Главный поток. Данные пришли от клиента — проверяй всё, ничему не верь на слово.
 */
public final class ModMessageEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final String type;
    private final JsonObject data;

    public ModMessageEvent(@NotNull Player player, @NotNull String type, @NotNull JsonObject data) {
        super(player);
        this.type = type;
        this.data = data;
    }

    public @NotNull String type() { return type; }
    public @NotNull JsonObject data() { return data; }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
