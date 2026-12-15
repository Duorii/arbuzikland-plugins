package fun.arbuzikland.core;

import fun.arbuzikland.api.event.StatChangeEvent;
import fun.arbuzikland.api.stats.StatEntry;
import fun.arbuzikland.api.stats.StatsApi;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Счётчики игроков: строка на (игрок, сезон, ключ) и такая же со звёздочкой вместо сезона — «за всё время».
 * Значения онлайн-игроков за сезон — в памяти (грузятся при входе, ещё в асинхронном потоке).
 */
final class CoreStats implements StatsApi, Listener {
    static final String ALL_TIME = "*";
    private static final Pattern KEY = Pattern.compile("[a-z0-9_]+\\.[a-z0-9_.]+");

    private final Plugin plugin;
    private final Database db;
    private volatile String season;
    private final Map<UUID, Map<String, Long>> online = new ConcurrentHashMap<>();

    CoreStats(Plugin plugin, Database db, String season) {
        this.plugin = plugin;
        this.db = db;
        this.season = season;
    }

    void season(String season) {
        this.season = season;
        // кэш был за старый сезон — перечитать для всех в сети
        for (UUID id : online.keySet()) {
            db.run(c -> loadAll(c, id)).thenAccept(m -> online.computeIfPresent(id, (k, v) -> m));
        }
    }

    @Override
    public String season() {
        return season;
    }

    private static void checkKey(String key) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("ключ статистики — «плагин.что» латиницей: " + key);
        }
    }

    @Override
    public void add(UUID player, String key, long delta) {
        checkKey(key);
        if (delta == 0) return;
        String s = season;
        Map<String, Long> m = online.get(player);
        if (m != null) {
            long before = m.getOrDefault(key, 0L);
            long after = m.merge(key, delta, Long::sum);
            fire(player, key, before, after);
        }
        db.run(c -> {
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO stats (uuid, season, key, value) VALUES (?, ?, ?, ?)
                    ON CONFLICT (uuid, season, key) DO UPDATE SET value = value + excluded.value""")) {
                for (String sc : new String[]{s, ALL_TIME}) {
                    ps.setString(1, player.toString());
                    ps.setString(2, sc);
                    ps.setString(3, key);
                    ps.setLong(4, delta);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }

    @Override
    public void max(UUID player, String key, long value) {
        checkKey(key);
        String s = season;
        Map<String, Long> m = online.get(player);
        if (m != null) {
            long before = m.getOrDefault(key, 0L);
            if (value > before) {
                m.put(key, value);
                fire(player, key, before, value);
            }
        }
        db.run(c -> {
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO stats (uuid, season, key, value) VALUES (?, ?, ?, ?)
                    ON CONFLICT (uuid, season, key) DO UPDATE SET value = MAX(value, excluded.value)""")) {
                for (String sc : new String[]{s, ALL_TIME}) {
                    ps.setString(1, player.toString());
                    ps.setString(2, sc);
                    ps.setString(3, key);
                    ps.setLong(4, value);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }

    private void fire(UUID player, String key, long before, long after) {
        if (before == after || !plugin.isEnabled()) return;
        Runnable call = () -> Bukkit.getPluginManager().callEvent(new StatChangeEvent(player, key, before, after));
        if (Bukkit.isPrimaryThread()) call.run();
        else Bukkit.getScheduler().runTask(plugin, call);
    }

    @Override
    public long cached(UUID player, String key) {
        Map<String, Long> m = online.get(player);
        return m == null ? 0 : m.getOrDefault(key, 0L);
    }

    @Override
    public CompletableFuture<Long> load(UUID player, String key, boolean allTime) {
        String s = allTime ? ALL_TIME : season;
        return db.run(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT value FROM stats WHERE uuid = ? AND season = ? AND key = ?")) {
                ps.setString(1, player.toString());
                ps.setString(2, s);
                ps.setString(3, key);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getLong(1) : 0L;
                }
            }
        });
    }

    @Override
    public CompletableFuture<List<StatEntry>> top(String key, int limit, boolean allTime) {
        String s = allTime ? ALL_TIME : season;
        int n = Math.max(1, Math.min(100, limit));
        return db.run(c -> {
            List<StatEntry> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("""
                    SELECT s.uuid, COALESCE(n.name, '?'), s.value FROM stats s
                    LEFT JOIN names n ON n.uuid = s.uuid
                    WHERE s.key = ? AND s.season = ? ORDER BY s.value DESC LIMIT ?""")) {
                ps.setString(1, key);
                ps.setString(2, s);
                ps.setInt(3, n);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(new StatEntry(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getLong(3)));
                    }
                }
            }
            return out;
        });
    }

    /** Все ключи игрока за сезон или за всё время — для /arbuzik стат. */
    CompletableFuture<Map<String, Long>> all(UUID player, boolean allTime) {
        if (!allTime) return db.run(c -> loadAll(c, player));
        return db.run(c -> loadAll(c, player, ALL_TIME));
    }

    private Map<String, Long> loadAll(java.sql.Connection c, UUID id) throws java.sql.SQLException {
        return loadAll(c, id, season);
    }

    private static Map<String, Long> loadAll(java.sql.Connection c, UUID id, String season) throws java.sql.SQLException {
        Map<String, Long> m = new ConcurrentHashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT key, value FROM stats WHERE uuid = ? AND season = ?")) {
            ps.setString(1, id.toString());
            ps.setString(2, season);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) m.put(rs.getString(1), rs.getLong(2));
            }
        }
        return m;
    }

    CompletableFuture<UUID> findByName(String name) {
        return db.run(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT uuid FROM names WHERE name = ? COLLATE NOCASE")) {
                ps.setString(1, name);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? UUID.fromString(rs.getString(1)) : null;
                }
            }
        });
    }

    // ================================================================= вход и выход

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        if (e.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) return;
        UUID id = e.getUniqueId();
        String name = e.getName();
        try {
            // асинхронный поток входа: можно подождать базу, сервер не тормозит
            Map<String, Long> m = db.run(c -> {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO names (uuid, name) VALUES (?, ?) ON CONFLICT (uuid) DO UPDATE SET name = excluded.name")) {
                    ps.setString(1, id.toString());
                    ps.setString(2, name);
                    ps.executeUpdate();
                }
                return loadAll(c, id);
            }).get(5, java.util.concurrent.TimeUnit.SECONDS);
            online.put(id, m);
        } catch (Exception ex) {
            plugin.getLogger().warning("Статистика " + name + " не загрузилась: " + ex.getMessage());
            online.put(id, new ConcurrentHashMap<>());
        }
    }

    /** Игроки, уже бывшие в сети при запуске плагина. */
    void loadOnline() {
        for (var p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            online.put(id, new ConcurrentHashMap<>());
            db.run(c -> loadAll(c, id)).thenAccept(m -> online.computeIfPresent(id, (k, v) -> {
                // то, что успели прибавить до загрузки, уже в базе — берём базу
                return m;
            }));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        online.remove(e.getPlayer().getUniqueId());
    }

    Map<String, Long> snapshot(UUID id) {
        Map<String, Long> m = online.get(id);
        return m == null ? Map.of() : new HashMap<>(m);
    }
}
