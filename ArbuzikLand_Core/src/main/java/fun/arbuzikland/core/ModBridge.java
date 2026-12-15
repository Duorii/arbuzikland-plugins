package fun.arbuzikland.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fun.arbuzikland.api.event.ModMessageEvent;
import fun.arbuzikland.api.event.ModReadyEvent;
import fun.arbuzikland.api.mod.ModApi;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Единый канал arbuzik:core и учёт, у кого стоит мод. Формат как у остальных каналов мода:
 * VarInt-длина + UTF-8 JSON.
 */
final class ModBridge implements ModApi, Listener, PluginMessageListener {
    /** Не больше стольких байт от клиента за сообщение (защита от мусора). */
    static final int MAX_IN = 32 * 1024;

    private final Plugin plugin;
    private final Set<UUID> ready = ConcurrentHashMap.newKeySet();
    private final Set<String> outgoing = ConcurrentHashMap.newKeySet();

    ModBridge(Plugin plugin) {
        this.plugin = plugin;
    }

    void start() {
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, this);
        outgoing.add(CHANNEL);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (hasMod(p)) ready.add(p.getUniqueId());
        }
    }

    void stop() {
        Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin);
        Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin);
    }

    int modded() {
        return ready.size();
    }

    @Override
    public boolean hasMod(Player player) {
        for (String ch : player.getListeningPluginChannels()) {
            if (ch.startsWith("arbuzik:")) return true;
        }
        return false;
    }

    @Override
    public boolean listens(Player player, String channel) {
        return player.getListeningPluginChannels().contains(channel);
    }

    @Override
    public boolean send(Player player, String type, JsonObject data) {
        if (!supportsCore(player)) return false;
        player.sendPluginMessage(plugin, CHANNEL, encode(envelope(type, data)));
        return true;
    }

    @Override
    public void broadcast(String type, JsonObject data) {
        byte[] bytes = null;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!supportsCore(p)) continue;
            if (bytes == null) bytes = encode(envelope(type, data));
            p.sendPluginMessage(plugin, CHANNEL, bytes);
        }
    }

    @Override
    public boolean sendRaw(Player player, String channel, String json) {
        if (!channel.startsWith("arbuzik:")) {
            throw new IllegalArgumentException("ядро шлёт только в каналы arbuzik:*, а не " + channel);
        }
        if (!listens(player, channel)) return false;
        if (outgoing.add(channel)) {
            Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, channel);
        }
        player.sendPluginMessage(plugin, channel, encode(json));
        return true;
    }

    static String envelope(String type, JsonObject data) {
        JsonObject o = new JsonObject();
        o.addProperty("v", VERSION);
        o.addProperty("t", type);
        o.add("d", data == null ? new JsonObject() : data);
        return o.toString();
    }

    /** VarInt длина + UTF-8. */
    static byte[] encode(String json) {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream out = new ByteArrayOutputStream(body.length + 5);
        int v = body.length;
        while ((v & ~0x7F) != 0) {
            out.write((v & 0x7F) | 0x80);
            v >>>= 7;
        }
        out.write(v);
        out.writeBytes(body);
        return out.toByteArray();
    }

    /** Обратное к {@link #encode}; null — испорченное сообщение. */
    static String decode(byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_IN) return null;
        int len = 0;
        int shift = 0;
        int i = 0;
        while (true) {
            if (i >= bytes.length || shift > 28) return null;
            int b = bytes[i++] & 0xFF;
            len |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) break;
            shift += 7;
        }
        if (len < 0 || len != bytes.length - i) return null;
        return new String(bytes, i, len, StandardCharsets.UTF_8);
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte @NotNull [] message) {
        if (!CHANNEL.equals(channel)) return;
        String json = decode(message);
        if (json == null) return;
        try {
            JsonElement el = JsonParser.parseString(json);
            if (!el.isJsonObject()) return;
            JsonObject o = el.getAsJsonObject();
            if (!o.has("t") || !o.get("t").isJsonPrimitive()) return;
            String type = o.get("t").getAsString();
            if (type.isEmpty() || type.length() > 64) return;
            JsonObject data = o.has("d") && o.get("d").isJsonObject() ? o.getAsJsonObject("d") : new JsonObject();
            Bukkit.getPluginManager().callEvent(new ModMessageEvent(player, type, data));
        } catch (RuntimeException ignored) {
            // клиент прислал не JSON — молча игнорируем
        }
    }

    @EventHandler
    public void onRegister(PlayerRegisterChannelEvent e) {
        if (!e.getChannel().startsWith("arbuzik:")) return;
        if (ready.add(e.getPlayer().getUniqueId())) {
            Bukkit.getPluginManager().callEvent(new ModReadyEvent(e.getPlayer()));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        ready.remove(e.getPlayer().getUniqueId());
    }
}
