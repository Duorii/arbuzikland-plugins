package fun.arbuzikland.fishing.storage;

import fun.arbuzikland.fishing.model.CollectionEntry;
import fun.arbuzikland.fishing.model.FishRecord;
import fun.arbuzikland.fishing.skill.Profile;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * База рыбалки: plugins/ArbuzikLand_Fishing/fishing.db (SQLite).
 *
 * Профили, коллекции и рекорды живут в памяти; при старте читаются один раз, а изменения
 * пишутся очередью в отдельном потоке — главный поток диск не ждёт.
 * Таблица catches — журнал всех уловов (пригодится сайту и для разборов).
 */
public final class FishingStorage {

    @FunctionalInterface
    public interface SqlTask {
        void run(Connection c) throws SQLException;
    }

    public record Loaded(Map<UUID, Profile> profiles, Map<String, FishRecord> records, long lastTournamentId) {}

    public record TournamentRow(UUID uuid, String name, double score, int fish, int place, long prize) {}

    private final File file;
    private final Logger log;
    private final ExecutorService executor;
    private Connection connection;

    public FishingStorage(File file, Logger log) {
        this.file = file;
        this.log = log;
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "ArbuzikFishing-DB");
            t.setDaemon(true);
            return t;
        });
    }

    public void open() throws SQLException {
        File dir = file.getParentFile();
        if (dir != null && !dir.exists() && !dir.mkdirs()) {
            throw new SQLException("не создать папку " + dir);
        }
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new SQLException("в сервере нет драйвера SQLite", e);
        }
        connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL");
            st.execute("PRAGMA busy_timeout=5000");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS players (
                        uuid TEXT PRIMARY KEY,
                        name TEXT NOT NULL,
                        xp INTEGER NOT NULL DEFAULT 0,
                        skills TEXT NOT NULL DEFAULT '',
                        caught INTEGER NOT NULL DEFAULT 0,
                        total_weight REAL NOT NULL DEFAULT 0,
                        earned INTEGER NOT NULL DEFAULT 0,
                        legendaries INTEGER NOT NULL DEFAULT 0,
                        tournament_wins INTEGER NOT NULL DEFAULT 0,
                        updated_at INTEGER NOT NULL DEFAULT 0
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS collection (
                        uuid TEXT NOT NULL,
                        fish TEXT NOT NULL,
                        count INTEGER NOT NULL,
                        best_length REAL NOT NULL,
                        best_weight REAL NOT NULL,
                        first_at INTEGER NOT NULL,
                        PRIMARY KEY (uuid, fish)
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS records (
                        fish TEXT PRIMARY KEY,
                        uuid TEXT NOT NULL,
                        name TEXT NOT NULL,
                        length REAL NOT NULL,
                        weight REAL NOT NULL,
                        at INTEGER NOT NULL
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS catches (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        uuid TEXT NOT NULL,
                        name TEXT NOT NULL,
                        fish TEXT NOT NULL,
                        rarity TEXT NOT NULL,
                        water TEXT NOT NULL,
                        length REAL NOT NULL,
                        weight REAL NOT NULL,
                        price INTEGER NOT NULL,
                        tournament INTEGER,
                        at INTEGER NOT NULL
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS catches_uuid ON catches(uuid)");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS tournaments (
                        id INTEGER PRIMARY KEY,
                        started_at INTEGER NOT NULL,
                        ended_at INTEGER NOT NULL,
                        mode TEXT NOT NULL,
                        participants INTEGER NOT NULL
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS tournament_results (
                        tournament INTEGER NOT NULL,
                        uuid TEXT NOT NULL,
                        name TEXT NOT NULL,
                        score REAL NOT NULL,
                        fish INTEGER NOT NULL,
                        place INTEGER NOT NULL,
                        prize INTEGER NOT NULL,
                        PRIMARY KEY (tournament, uuid)
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS sales (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        uuid TEXT NOT NULL,
                        fish_count INTEGER NOT NULL,
                        coins INTEGER NOT NULL,
                        at INTEGER NOT NULL
                    )""");
        }
    }

    public Loaded loadAll() throws SQLException {
        Map<UUID, Profile> profiles = new HashMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM players")) {
            while (rs.next()) {
                UUID id = UUID.fromString(rs.getString("uuid"));
                Profile p = new Profile(id, rs.getString("name"));
                p.xp(rs.getLong("xp"));
                p.parseSkills(rs.getString("skills"));
                p.caught(rs.getLong("caught"));
                p.totalWeight(rs.getDouble("total_weight"));
                p.earned(rs.getLong("earned"));
                p.legendaries(rs.getInt("legendaries"));
                p.tournamentWins(rs.getInt("tournament_wins"));
                profiles.put(id, p);
            }
        }
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM collection")) {
            while (rs.next()) {
                Profile p = profiles.get(UUID.fromString(rs.getString("uuid")));
                if (p == null) {
                    continue;
                }
                p.collection().put(rs.getString("fish"), new CollectionEntry(rs.getInt("count"),
                        rs.getDouble("best_length"), rs.getDouble("best_weight"), rs.getLong("first_at")));
            }
        }
        Map<String, FishRecord> records = new HashMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM records")) {
            while (rs.next()) {
                FishRecord r = new FishRecord(rs.getString("fish"), UUID.fromString(rs.getString("uuid")),
                        rs.getString("name"), rs.getDouble("length"), rs.getDouble("weight"), rs.getLong("at"));
                records.put(r.fish(), r);
            }
        }
        long lastT = 0;
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM tournaments")) {
            if (rs.next()) {
                lastT = rs.getLong(1);
            }
        }
        return new Loaded(profiles, records, lastT);
    }

    // ------------------------------------------------------------------ записи (в очередь)

    public void saveProfile(Profile p) {
        String uuid = p.uuid().toString();
        String name = p.name();
        long xp = p.xp();
        String skills = p.skillsString();
        long caught = p.caught();
        double weight = p.totalWeight();
        long earned = p.earned();
        int leg = p.legendaries();
        int wins = p.tournamentWins();
        long now = System.currentTimeMillis();
        submit(c -> {
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO players (uuid, name, xp, skills, caught, total_weight, earned, legendaries, tournament_wins, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT(uuid) DO UPDATE SET name=excluded.name, xp=excluded.xp, skills=excluded.skills,
                        caught=excluded.caught, total_weight=excluded.total_weight, earned=excluded.earned,
                        legendaries=excluded.legendaries, tournament_wins=excluded.tournament_wins, updated_at=excluded.updated_at
                    """)) {
                ps.setString(1, uuid);
                ps.setString(2, name);
                ps.setLong(3, xp);
                ps.setString(4, skills);
                ps.setLong(5, caught);
                ps.setDouble(6, weight);
                ps.setLong(7, earned);
                ps.setInt(8, leg);
                ps.setInt(9, wins);
                ps.setLong(10, now);
                ps.executeUpdate();
            }
        });
    }

    public void saveCollection(UUID uuid, String fish, CollectionEntry e) {
        String u = uuid.toString();
        int count = e.count;
        double len = e.bestLength;
        double w = e.bestWeight;
        long first = e.firstAt;
        submit(c -> {
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO collection (uuid, fish, count, best_length, best_weight, first_at) VALUES (?, ?, ?, ?, ?, ?)
                    ON CONFLICT(uuid, fish) DO UPDATE SET count=excluded.count, best_length=excluded.best_length,
                        best_weight=excluded.best_weight
                    """)) {
                ps.setString(1, u);
                ps.setString(2, fish);
                ps.setInt(3, count);
                ps.setDouble(4, len);
                ps.setDouble(5, w);
                ps.setLong(6, first);
                ps.executeUpdate();
            }
        });
    }

    public void saveRecord(FishRecord r) {
        submit(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT OR REPLACE INTO records (fish, uuid, name, length, weight, at) VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, r.fish());
                ps.setString(2, r.uuid().toString());
                ps.setString(3, r.name());
                ps.setDouble(4, r.length());
                ps.setDouble(5, r.weight());
                ps.setLong(6, r.at());
                ps.executeUpdate();
            }
        });
    }

    public void logCatch(UUID uuid, String name, String fish, String rarity, String water, double length, double weight,
                         long price, Long tournament) {
        long now = System.currentTimeMillis();
        submit(c -> {
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO catches (uuid, name, fish, rarity, water, length, weight, price, tournament, at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")) {
                ps.setString(1, uuid.toString());
                ps.setString(2, name);
                ps.setString(3, fish);
                ps.setString(4, rarity);
                ps.setString(5, water);
                ps.setDouble(6, length);
                ps.setDouble(7, weight);
                ps.setLong(8, price);
                if (tournament == null) {
                    ps.setNull(9, java.sql.Types.INTEGER);
                } else {
                    ps.setLong(9, tournament);
                }
                ps.setLong(10, now);
                ps.executeUpdate();
            }
        });
    }

    public void logSale(UUID uuid, int count, long coins) {
        long now = System.currentTimeMillis();
        submit(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO sales (uuid, fish_count, coins, at) VALUES (?, ?, ?, ?)")) {
                ps.setString(1, uuid.toString());
                ps.setInt(2, count);
                ps.setLong(3, coins);
                ps.setLong(4, now);
                ps.executeUpdate();
            }
        });
    }

    public void saveTournament(long id, long started, long ended, String mode, List<TournamentRow> rows) {
        List<TournamentRow> copy = new ArrayList<>(rows);
        submit(c -> {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT OR REPLACE INTO tournaments (id, started_at, ended_at, mode, participants) VALUES (?, ?, ?, ?, ?)")) {
                    ps.setLong(1, id);
                    ps.setLong(2, started);
                    ps.setLong(3, ended);
                    ps.setString(4, mode);
                    ps.setInt(5, copy.size());
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement("""
                        INSERT OR REPLACE INTO tournament_results (tournament, uuid, name, score, fish, place, prize)
                        VALUES (?, ?, ?, ?, ?, ?, ?)""")) {
                    for (TournamentRow r : copy) {
                        ps.setLong(1, id);
                        ps.setString(2, r.uuid().toString());
                        ps.setString(3, r.name());
                        ps.setDouble(4, r.score());
                        ps.setInt(5, r.fish());
                        ps.setInt(6, r.place());
                        ps.setLong(7, r.prize());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(auto);
            }
        });
    }

    /** Новый сезон: стереть прогресс игроков (навыки, коллекции, рекорды). Журналы остаются. */
    public void wipeProgress() {
        submit(c -> {
            try (Statement st = c.createStatement()) {
                st.execute("DELETE FROM players");
                st.execute("DELETE FROM collection");
                st.execute("DELETE FROM records");
            }
        });
    }

    private void submit(SqlTask task) {
        if (executor.isShutdown()) {
            return;
        }
        executor.execute(() -> {
            try {
                task.run(connection);
            } catch (SQLException e) {
                log.log(Level.WARNING, "Ошибка базы рыбалки", e);
            }
        });
    }

    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                log.warning("База рыбалки не успела дописать очередь за 10 секунд.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
                // закрываемся всё равно
            }
        }
    }
}
