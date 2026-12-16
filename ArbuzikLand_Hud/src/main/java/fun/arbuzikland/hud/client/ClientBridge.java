package fun.arbuzikland.hud.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fun.arbuzikland.hud.ArbuzikHud;
import fun.arbuzikland.hud.friends.FriendService;
import fun.arbuzikland.hud.stats.StatsService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Связь с клиентским модом arbuzik-client.
 * Сервер → клиент: {@code arbuzik:hud} (JSON с монетами, ломтиками, статистикой, друзьями, рангами).
 * Клиент → сервер: {@code arbuzik:hud_action} (действия с друзьями из TAB-меню).
 * Формат: VarInt длина + UTF-8 JSON, как у arbuzik:menu_state. Описание: PROTOCOL.md.
 */
public final class ClientBridge implements Listener, PluginMessageListener {

    public static final String HUD = "arbuzik:hud";
    public static final String ACTION = "arbuzik:hud_action";
    private static final int MAX_ACTIONS_PER_SECOND = 5;

    private final ArbuzikHud plugin;
    private final Set<UUID> modded = new HashSet<>();
    private final Map<UUID, String> lastSent = new HashMap<>();
    private final Map<UUID, long[]> rate = new HashMap<>();

    public ClientBridge(ArbuzikHud plugin) {
        this.plugin = plugin;
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, HUD);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, ACTION, this);
    }

    public void shutdown() {
        Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, HUD);
        Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, ACTION, this);
    }

    public boolean hasMod(Player p) {
        return modded.contains(p.getUniqueId());
    }

    @EventHandler
    public void onRegister(PlayerRegisterChannelEvent event) {
        if (!HUD.equals(event.getChannel())) {
            return;
        }
        Player p = event.getPlayer();
        if (modded.add(p.getUniqueId())) {
            plugin.hud().setModded(p, true);
            push(p, true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        modded.remove(id);
        lastSent.remove(id);
        rate.remove(id);
    }

    /** Раз в секунду: отправить тем, у кого что-то поменялось. */
    public void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (modded.contains(p.getUniqueId())) {
                push(p, false);
            }
        }
    }

    /** Отправить состояние сразу (например, после действия с друзьями). */
    public void pushNow(Player p) {
        if (p != null && modded.contains(p.getUniqueId())) {
            push(p, false);
        }
    }

    private void push(Player p, boolean force) {
        String json = build(p).toString();
        if (!force && json.equals(lastSent.get(p.getUniqueId()))) {
            return;
        }
        lastSent.put(p.getUniqueId(), json);
        p.sendPluginMessage(plugin, HUD, encode(json));
    }

    private JsonObject build(Player p) {
        JsonObject o = new JsonObject();
        double coins = plugin.vault().balance(p);
        if (Math.abs(coins - Math.rint(coins)) < 0.005) {
            o.addProperty("coins", (long) Math.rint(coins));
        } else {
            o.addProperty("coins", Math.round(coins * 100) / 100.0);
        }
        long slices = plugin.slices().lookOnline(p.getUniqueId());
        if (slices >= 0) {
            o.addProperty("slices", slices);
        }

        Component rank = plugin.hud().rank(p);
        o.addProperty("rank", plain(rank));
        o.addProperty("rankColor", color(rank));
        icon(o, p);
        o.addProperty("subscription", "");
        o.addProperty("subscriptionColor", "");

        StatsService.Counters c = plugin.stats().counters(p.getUniqueId());
        JsonObject today = new JsonObject();
        JsonObject season = new JsonObject();
        today.addProperty("kills", c == null ? 0 : c.dayKills);
        today.addProperty("deaths", c == null ? 0 : c.dayDeaths);
        season.addProperty("kills", c == null ? 0 : c.seasonKills);
        season.addProperty("deaths", c == null ? 0 : c.seasonDeaths);
        o.add("today", today);
        o.add("season", season);
        ZoneId zone = plugin.hud().zone();
        o.addProperty("todayResetAt", LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli());

        JsonArray dangerous = new JsonArray();
        for (StatsService.Killer k : plugin.stats().dangerous(5)) {
            JsonObject e = new JsonObject();
            e.addProperty("name", k.name());
            e.addProperty("kills", k.kills());
            dangerous.add(e);
        }
        o.add("dangerous", dangerous);

        FriendService fs = plugin.friends();
        List<FriendService.Friend> list = new ArrayList<>(fs.friendsOf(p.getUniqueId()));
        list.sort(Comparator.comparing((FriendService.Friend f) -> Bukkit.getPlayer(f.uuid()) == null)
                .thenComparing(f -> f.name().toLowerCase()));
        JsonArray friends = new JsonArray();
        for (FriendService.Friend f : list) {
            JsonObject e = new JsonObject();
            Player on = Bukkit.getPlayer(f.uuid());
            e.addProperty("name", on != null ? on.getName() : f.name());
            e.addProperty("online", on != null);
            if (on != null) {
                Component r = plugin.hud().rank(on);
                e.addProperty("rank", plain(r));
                e.addProperty("rankColor", color(r));
                icon(e, on);
            }
            friends.add(e);
        }
        o.add("friends", friends);
        JsonArray requests = new JsonArray();
        fs.incoming(p.getUniqueId()).forEach(requests::add);
        o.add("friendRequests", requests);

        JsonObject players = new JsonObject();
        for (Player other : Bukkit.getOnlinePlayers()) {
            JsonObject e = new JsonObject();
            Component r = plugin.hud().rank(other);
            e.addProperty("rank", plain(r));
            e.addProperty("rankColor", color(r));
            icon(e, other);
            e.addProperty("order", plugin.hud().order(other));
            e.addProperty("friend", fs.areFriends(p.getUniqueId(), other.getUniqueId()));
            players.add(other.getName(), e);
        }
        o.add("players", players);

        long wipeAt = plugin.hud().wipeAtMillis();
        if (wipeAt > 0) {
            o.addProperty("wipeAt", wipeAt);
        }
        o.addProperty("season_no", plugin.getConfig().getInt("season.number", 1));
        // TPS округляем до десятых, чтобы пакет не уходил каждую секунду из-за мелких колебаний.
        o.addProperty("tps", Math.round(Math.min(20.0, Bukkit.getTPS()[0]) * 10) / 10.0);
        o.addProperty("maxPlayers", Bukkit.getMaxPlayers());
        return o;
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!ACTION.equals(channel)) {
            return;
        }
        long now = System.currentTimeMillis();
        long[] r = rate.computeIfAbsent(player.getUniqueId(), k -> new long[]{now, 0});
        if (now - r[0] >= 1000) {
            r[0] = now;
            r[1] = 0;
        }
        if (++r[1] > MAX_ACTIONS_PER_SECOND) {
            return;
        }
        try {
            String json = decode(message);
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            String action = o.has("action") ? o.get("action").getAsString() : "";
            String name = o.has("name") ? o.get("name").getAsString() : "";
            plugin.friends().handle(player, action, name);
            // Ответ: свежее состояние обоим участникам.
            pushNow(player);
            pushNow(Bukkit.getPlayerExact(name));
        } catch (RuntimeException e) {
            plugin.getLogger().fine("Кривой arbuzik:hud_action от " + player.getName() + ": " + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- кодирование

    static byte[] encode(String json) {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream out = new ByteArrayOutputStream(body.length + 5);
        int v = body.length;
        while ((v & ~0x7F) != 0) {
            out.write((v & 0x7F) | 0x80);
            v >>>= 7;
        }
        out.write(v);
        out.write(body, 0, body.length);
        return out.toByteArray();
    }

    static String decode(byte[] data) {
        int len = 0;
        int shift = 0;
        int i = 0;
        while (true) {
            if (i >= data.length || shift > 28) {
                throw new IllegalArgumentException("плохой VarInt");
            }
            int b = data[i++] & 0xFF;
            len |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) {
                break;
            }
            shift += 7;
        }
        if (len < 0 || len > 4096 || i + len > data.length) {
            throw new IllegalArgumentException("плохая длина " + len);
        }
        return new String(data, i, len, StandardCharsets.UTF_8);
    }

    private static String plain(Component c) {
        // значки шрифтом мода (U+E000..F8FF) в тексте ранга не нужны: мод рисует значок по rankIcon
        return PlainTextComponentSerializer.plainText().serialize(c).replaceAll("[\\uE000-\\uF8FF]", "").trim();
    }

    /** Значок ранга/роли для мода: имя картинки arbuzik:textures/item/ranks/emblem_<rankIcon>.png. */
    private void icon(JsonObject o, Player p) {
        String icon = plugin.hud().rankIcon(p);
        if (icon != null) {
            o.addProperty("rankIcon", icon);
        }
    }

    /** Первый цвет, найденный в компоненте (для градиента — цвет первой буквы). */
    private static String color(Component c) {
        TextColor col = firstColor(c);
        return col == null ? "#FFFFFF" : col.asHexString().toUpperCase();
    }

    private static TextColor firstColor(Component c) {
        if (c.color() != null) {
            return c.color();
        }
        for (Component child : c.children()) {
            TextColor t = firstColor(child);
            if (t != null) {
                return t;
            }
        }
        return null;
    }
}
