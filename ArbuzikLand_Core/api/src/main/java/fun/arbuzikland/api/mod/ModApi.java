package fun.arbuzikland.api.mod;

import com.google.gson.JsonObject;
import org.bukkit.entity.Player;

/**
 * Связь с клиентским модом arbuzik-client. Поставщик — ArbuzikLand_Core.
 *
 * <p>Единый канал {@value #CHANNEL}: каждое сообщение — VarInt-длина + UTF-8 JSON
 * {@code {"v":1,"t":"<тип>","d":{...}}} в обе стороны. Входящие приходят событием
 * {@link fun.arbuzikland.api.event.ModMessageEvent}. Старые каналы (arbuzik:hud, arbuzik:pvp…)
 * продолжают работать как были.</p>
 */
public interface ModApi {

    String CHANNEL = "arbuzik:core";
    int VERSION = 1;

    /** У игрока мод лаунчера (он объявил хоть один канал arbuzik:*). */
    boolean hasMod(Player player);

    /** Слушает ли мод игрока этот канал. */
    boolean listens(Player player, String channel);

    /** Слушает ли мод единый канал {@value #CHANNEL}. */
    default boolean supportsCore(Player player) {
        return listens(player, CHANNEL);
    }

    /** Отправить сообщение типа {@code type} в единый канал. false — мод его не слушает. */
    boolean send(Player player, String type, JsonObject data);

    /** Отправить всем, у кого мод слушает единый канал. */
    void broadcast(String type, JsonObject data);

    /** Отправить готовый JSON в любой канал arbuzik:* (VarInt-длина + UTF-8). false — мод его не слушает. */
    boolean sendRaw(Player player, String channel, String json);
}
