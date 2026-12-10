package fun.arbuzikland.hud.stats;

import fun.arbuzikland.hud.ArbuzikHud;
import fun.arbuzikland.hud.storage.Database;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Убийства игроков и смерти: за сегодня и за сезон, плюс «Самые опасные» — топ убийц за день.
 * Счётчики онлайн-игроков живут в памяти (главный поток), в базу пишем асинхронно.
 */
public final class StatsService implements Listener {

    /** Счётчики игрока: сегодня и за сезон. */
    public static final class Counters {
        public int dayKills;
        public int dayDeaths;
        public int seasonKills;
        public int seasonDeaths;
    }

    public record Killer(String name, int kills) {
    }

    private final ArbuzikHud plugin;
    private final Database db;
    private final Map<UUID, Counters> online = new HashMap<>();
    /** Все, кто сегодня кого-то убил (для «Самых опасных»). */
    private final Map<UUID, Killer> todayKillers = new HashMap<>();
    private String today;
    private int season;

    public StatsService(ArbuzikHud plugin, Database db) throws SQLException {
        this.plugin = plugin;
        this.db = db;
        try (Statement st = db.connection().createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS pvp_stats (
                      uuid   TEXT NOT NULL,
                      season INTEGER NOT NULL,
                      day    TEXT NOT NULL,
                      name   TEXT NOT NULL,
                      kills  INTEGER NOT NULL DEFAULT 0,
                      deaths INTEGER NOT NULL DEFAULT 0,
                      PRIMARY KEY (uuid, season, day)
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS pvp_stats_day ON pvp_stats(season, day)");
        }
        season = plugin.getConfig().getInt("season.number", 1);
        today = LocalDate.now(zone()).toString();
        loadTodayKillers();
    }

    private ZoneId zone() {
        return plugin.hud() == null ? ZoneId.systemDefault() : plugin.hud().zone();
    }

    /** Раз в секунду: смена дня в полночь и смена номера сезона после /худ перезагрузить. */
    public void tick() {
        int cfgSeason = plugin.getConfig().getInt("season.number", 1);
        String now = LocalDate.now(zone()).toString();
        if (now.equals(today) && cfgSeason == season) {
            return;
        }
        boolean newSeason = cfgSeason != season;
        today = now;
        season = cfgSeason;
        todayKillers.clear();
        for (Counters c : online.values()) {
            c.dayKills = 0;
            c.dayDeaths = 0;
            if (newSeason) {
                c.seasonKills = 0;
                c.seasonDeaths = 0;
            }
        }
        if (newSeason) {
            // Перечитать сезонные числа из базы (вдруг сезон вернули назад).
            for (Player p : Bukkit.getOnlinePlayers()) {
                load(p);
            }
        }
    }

    public Counters counters(UUID uuid) {
        return online.get(uuid);
    }

    /** Топ-N убийц за сегодня. */
    public List<Killer> dangerous(int limit) {
        List<Killer> list = new ArrayList<>(todayKillers.values());
        list.sort(Comparator.comparingInt(Killer::kills).reversed().thenComparing(Killer::name));
        return list.size() > limit ? list.subList(0, limit) : list;
    }

    public void load(Player player) {
        UUID id = player.getUniqueId();
        int s = season;
        String d = today;
        online.putIfAbsent(id, new Counters());
        db.run(c -> read(c, id, s, d)).thenAccept(loaded -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (Bukkit.getPlayer(id) != null && s == season && d.equals(today)) {
                Counters cur = online.computeIfAbsent(id, k -> new Counters());
                // Если пока грузили, что-то уже случилось — складываем.
                cur.dayKills += loaded.dayKills;
                cur.dayDeaths += loaded.dayDeaths;
                cur.seasonKills += loaded.seasonKills;
                cur.seasonDeaths += loaded.seasonDeaths;
            }
        }));
    }

    public void unload(UUID uuid) {
        online.remove(uuid);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        add(victim, 0, 1);
        if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
            add(killer, 1, 0);
            todayKillers.merge(killer.getUniqueId(), new Killer(killer.getName(), 1),
                    (a, b) -> new Killer(killer.getName(), a.kills() + 1));
        }
    }

    private void add(Player p, int kills, int deaths) {
        Counters c = online.computeIfAbsent(p.getUniqueId(), k -> new Counters());
        c.dayKills += kills;
        c.dayDeaths += deaths;
        c.seasonKills += kills;
        c.seasonDeaths += deaths;
        UUID id = p.getUniqueId();
        String name = p.getName();
        int s = season;
        String d = today;
        db.run(con -> {
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO pvp_stats(uuid, season, day, name, kills, deaths) VALUES(?, ?, ?, ?, ?, ?) "
                            + "ON CONFLICT(uuid, season, day) DO UPDATE SET name = excluded.name, "
                            + "kills = kills + excluded.kills, deaths = deaths + excluded.deaths")) {
                ps.setString(1, id.toString());
                ps.setInt(2, s);
                ps.setString(3, d);
                ps.setString(4, name);
                ps.setInt(5, kills);
                ps.setInt(6, deaths);
                ps.executeUpdate();
            }
            return null;
        });
    }

    private static Counters read(Connection c, UUID id, int season, String day) throws SQLException {
        Counters out = new Counters();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COALESCE(SUM(kills),0), COALESCE(SUM(deaths),0), "
                        + "COALESCE(SUM(CASE WHEN day = ? THEN kills END),0), "
                        + "COALESCE(SUM(CASE WHEN day = ? THEN deaths END),0) "
                        + "FROM pvp_stats WHERE uuid = ? AND season = ?")) {
            ps.setString(1, day);
            ps.setString(2, day);
            ps.setString(3, id.toString());
            ps.setInt(4, season);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    out.seasonKills = rs.getInt(1);
                    out.seasonDeaths = rs.getInt(2);
                    out.dayKills = rs.getInt(3);
                    out.dayDeaths = rs.getInt(4);
                }
            }
        }
        return out;
    }

    /** При старте сервера: кто уже успел сегодня повоевать (синхронно, база только открылась). */
    private void loadTodayKillers() throws SQLException {
        try (PreparedStatement ps = db.connection().prepareStatement(
                "SELECT uuid, name, kills FROM pvp_stats WHERE season = ? AND day = ? AND kills > 0")) {
            ps.setInt(1, season);
            ps.setString(2, today);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    todayKillers.put(UUID.fromString(rs.getString(1)), new Killer(rs.getString(2), rs.getInt(3)));
                }
            }
        }
    }
}
