package fun.arbuzikland.hud.friends;

import fun.arbuzikland.hud.ArbuzikHud;
import fun.arbuzikland.hud.storage.Database;
import fun.arbuzikland.hud.util.Messages;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Друзья: заявки (в памяти, живут 5 минут) и дружба (в базе, взаимная).
 * Списки друзей онлайн-игроков кэшируются в главном потоке.
 */
public final class FriendService {

    private static final long REQUEST_TTL_MS = 5 * 60 * 1000L;

    public record Friend(UUID uuid, String name) {
    }

    private final ArbuzikHud plugin;
    private final Database db;
    private final Messages msg;
    /** uuid онлайн-игрока → его друзья (uuid → ник). */
    private final Map<UUID, Map<UUID, String>> friends = new HashMap<>();
    /** кому → (от кого → когда). */
    private final Map<UUID, Map<UUID, Long>> requests = new HashMap<>();

    public FriendService(ArbuzikHud plugin, Database db) throws SQLException {
        this.plugin = plugin;
        this.db = db;
        this.msg = plugin.messages();
        try (Statement st = db.connection().createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS friends (
                      uuid        TEXT NOT NULL,
                      friend      TEXT NOT NULL,
                      friend_name TEXT NOT NULL,
                      since       INTEGER NOT NULL,
                      PRIMARY KEY (uuid, friend)
                    )""");
        }
    }

    // ------------------------------------------------------------------ загрузка

    public void load(Player player) {
        UUID id = player.getUniqueId();
        String name = player.getName();
        db.run(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE friends SET friend_name = ? WHERE friend = ?")) {
                ps.setString(1, name);
                ps.setString(2, id.toString());
                ps.executeUpdate();
            }
            return read(c, id);
        }).thenAccept(list -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (Bukkit.getPlayer(id) != null) {
                friends.put(id, list);
                // У онлайн-друзей обновим ник (вдруг сменил).
                for (UUID f : list.keySet()) {
                    Map<UUID, String> theirs = friends.get(f);
                    if (theirs != null) {
                        theirs.put(id, name);
                    }
                }
            }
        }));
    }

    public void unload(UUID uuid) {
        friends.remove(uuid);
        requests.remove(uuid);
        for (Map<UUID, Long> m : requests.values()) {
            m.remove(uuid);
        }
    }

    private static Map<UUID, String> read(Connection c, UUID id) throws SQLException {
        Map<UUID, String> out = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT friend, friend_name FROM friends WHERE uuid = ? ORDER BY friend_name COLLATE NOCASE")) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.put(UUID.fromString(rs.getString(1)), rs.getString(2));
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ чтение для HUD

    public List<Friend> friendsOf(UUID player) {
        Map<UUID, String> m = friends.get(player);
        if (m == null) {
            return List.of();
        }
        List<Friend> out = new ArrayList<>();
        m.forEach((k, v) -> out.add(new Friend(k, v)));
        return out;
    }

    public boolean areFriends(UUID a, UUID b) {
        Map<UUID, String> m = friends.get(a);
        return m != null && m.containsKey(b);
    }

    /** Ники тех, кто прислал заявку этому игроку (не просроченные). */
    public List<String> incoming(UUID player) {
        Map<UUID, Long> m = requests.get(player);
        if (m == null) {
            return List.of();
        }
        long now = System.currentTimeMillis();
        m.values().removeIf(t -> now - t > REQUEST_TTL_MS);
        List<String> out = new ArrayList<>();
        for (UUID from : m.keySet()) {
            Player p = Bukkit.getPlayer(from);
            if (p != null) {
                out.add(p.getName());
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ действия

    /** Отправить заявку; если встречная уже есть — сразу дружим. */
    public void add(Player from, String targetName) {
        Player to = Bukkit.getPlayerExact(targetName);
        if (to == null) {
            msg.send(from, "friend-offline", Placeholder.unparsed("target", targetName));
            return;
        }
        if (to.equals(from)) {
            msg.send(from, "friend-self");
            return;
        }
        if (areFriends(from.getUniqueId(), to.getUniqueId())) {
            msg.send(from, "friend-already", Placeholder.unparsed("target", to.getName()));
            return;
        }
        if (hasRequest(from.getUniqueId(), to.getUniqueId())) {
            accept(from, to.getName());
            return;
        }
        int max = plugin.getConfig().getInt("friends.max", 50);
        if (friendsOf(from.getUniqueId()).size() >= max) {
            msg.send(from, "friend-limit", Placeholder.unparsed("max", String.valueOf(max)));
            return;
        }
        Map<UUID, Long> m = requests.computeIfAbsent(to.getUniqueId(), k -> new HashMap<>());
        boolean again = m.containsKey(from.getUniqueId());
        m.put(from.getUniqueId(), System.currentTimeMillis());
        msg.send(from, "friend-sent", Placeholder.unparsed("target", to.getName()));
        if (!again) {
            msg.sendWithName(to, "friend-request", "from", from.getName());
            to.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, Sound.Source.PLAYER, 0.7f, 1.4f));
        }
    }

    /** Принять заявку от targetName. */
    public void accept(Player me, String targetName) {
        Player from = Bukkit.getPlayerExact(targetName);
        if (from == null || !hasRequest(me.getUniqueId(), from.getUniqueId())) {
            msg.send(me, "friend-no-request", Placeholder.unparsed("target", targetName));
            return;
        }
        requests.getOrDefault(me.getUniqueId(), new HashMap<>()).remove(from.getUniqueId());
        Map<UUID, Long> back = requests.get(from.getUniqueId());
        if (back != null) {
            back.remove(me.getUniqueId());
        }
        link(me, from);
        msg.send(me, "friend-added", Placeholder.unparsed("target", from.getName()));
        msg.send(from, "friend-added", Placeholder.unparsed("target", me.getName()));
        Sound s = Sound.sound(org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, Sound.Source.PLAYER, 0.6f, 1.6f);
        me.playSound(s);
        from.playSound(s);
    }

    public void deny(Player me, String targetName) {
        Map<UUID, Long> m = requests.get(me.getUniqueId());
        UUID from = null;
        if (m != null) {
            for (UUID id : m.keySet()) {
                Player p = Bukkit.getPlayer(id);
                if (p != null && p.getName().equalsIgnoreCase(targetName)) {
                    from = id;
                }
            }
        }
        if (from == null) {
            msg.send(me, "friend-no-request", Placeholder.unparsed("target", targetName));
            return;
        }
        m.remove(from);
        msg.send(me, "friend-denied", Placeholder.unparsed("target", targetName));
    }

    public void remove(Player me, String targetName) {
        UUID target = null;
        String realName = targetName;
        for (Friend f : friendsOf(me.getUniqueId())) {
            if (f.name().equalsIgnoreCase(targetName)) {
                target = f.uuid();
                realName = f.name();
            }
        }
        if (target == null) {
            msg.send(me, "friend-not-friend", Placeholder.unparsed("target", targetName));
            return;
        }
        UUID a = me.getUniqueId();
        UUID b = target;
        Map<UUID, String> mine = friends.get(a);
        if (mine != null) {
            mine.remove(b);
        }
        Map<UUID, String> theirs = friends.get(b);
        if (theirs != null) {
            theirs.remove(a);
        }
        db.run(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM friends WHERE (uuid = ? AND friend = ?) OR (uuid = ? AND friend = ?)")) {
                ps.setString(1, a.toString());
                ps.setString(2, b.toString());
                ps.setString(3, b.toString());
                ps.setString(4, a.toString());
                ps.executeUpdate();
            }
            return null;
        });
        msg.send(me, "friend-removed", Placeholder.unparsed("target", realName));
    }

    public void list(Player me) {
        List<Friend> list = friendsOf(me.getUniqueId());
        if (list.isEmpty()) {
            msg.send(me, "friend-list-empty");
        } else {
            me.sendMessage(Messages.MM.deserialize("<#ff4d6d><b>Друзья</b></#ff4d6d> <gray>(" + list.size() + ")"));
            for (Friend f : list) {
                boolean on = Bukkit.getPlayer(f.uuid()) != null;
                me.sendMessage(Messages.MM.deserialize(
                        (on ? "<#7bd88f>●</#7bd88f> <white>" : "<dark_gray>●</dark_gray> <gray>") + "<name>",
                        Placeholder.unparsed("name", f.name())));
            }
        }
        for (String from : incoming(me.getUniqueId())) {
            msg.sendWithName(me, "friend-request", "from", from);
        }
    }

    private boolean hasRequest(UUID to, UUID from) {
        Map<UUID, Long> m = requests.get(to);
        if (m == null) {
            return false;
        }
        Long t = m.get(from);
        return t != null && System.currentTimeMillis() - t <= REQUEST_TTL_MS;
    }

    private void link(Player a, Player b) {
        friends.computeIfAbsent(a.getUniqueId(), k -> new LinkedHashMap<>()).put(b.getUniqueId(), b.getName());
        friends.computeIfAbsent(b.getUniqueId(), k -> new LinkedHashMap<>()).put(a.getUniqueId(), a.getName());
        UUID ai = a.getUniqueId();
        UUID bi = b.getUniqueId();
        String an = a.getName();
        String bn = b.getName();
        long now = System.currentTimeMillis();
        db.tx(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT OR REPLACE INTO friends(uuid, friend, friend_name, since) VALUES(?, ?, ?, ?)")) {
                ps.setString(1, ai.toString());
                ps.setString(2, bi.toString());
                ps.setString(3, bn);
                ps.setLong(4, now);
                ps.executeUpdate();
                ps.setString(1, bi.toString());
                ps.setString(2, ai.toString());
                ps.setString(3, an);
                ps.setLong(4, now);
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** Действие из меню мода или команды. */
    public void handle(Player p, String action, String name) {
        if (name == null || name.isBlank() || name.length() > 16) {
            return;
        }
        switch (action.toLowerCase(Locale.ROOT)) {
            case "friend_add" -> add(p, name);
            case "friend_accept" -> accept(p, name);
            case "friend_deny" -> deny(p, name);
            case "friend_remove" -> remove(p, name);
            default -> {
                // неизвестное действие — молча игнорируем
            }
        }
    }
}
