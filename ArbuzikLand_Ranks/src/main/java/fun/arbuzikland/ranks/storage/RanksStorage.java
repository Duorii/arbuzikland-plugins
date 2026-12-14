package fun.arbuzikland.ranks.storage;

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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * База рангов (plugins/ArbuzikLand_Ranks/ranks.db, SQLite): журнал выдач, подарки Чародеев,
 * цвета ников и сообщения для тех, кто был не в сети. Все запросы — в своём потоке,
 * главный поток диск не ждёт. Сами ранги и сроки хранит LuckPerms.
 */
public final class RanksStorage {

    @FunctionalInterface
    public interface SqlCall<T> {
        T call(Connection c) throws SQLException;
    }

    public record GrantRow(String granterName, String targetName, String rank, long at) {}

    private final File file;
    private final Logger log;
    private final ExecutorService executor;
    private Connection connection;

    public RanksStorage(File file, Logger log) {
        this.file = file;
        this.log = log;
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "ArbuzikRanks-DB");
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
                    CREATE TABLE IF NOT EXISTS history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        uuid TEXT NOT NULL,
                        name TEXT NOT NULL,
                        rank TEXT NOT NULL,
                        days INTEGER NOT NULL,
                        source TEXT NOT NULL,
                        by_name TEXT,
                        at INTEGER NOT NULL
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS history_uuid ON history(uuid)");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS grants (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        granter TEXT NOT NULL,
                        granter_name TEXT NOT NULL,
                        target TEXT NOT NULL,
                        target_name TEXT NOT NULL,
                        rank TEXT NOT NULL,
                        month TEXT NOT NULL,
                        at INTEGER NOT NULL
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS grants_granter ON grants(granter, month)");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS prefs (
                        uuid TEXT PRIMARY KEY,
                        name_color TEXT
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS notices (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        uuid TEXT NOT NULL,
                        text TEXT NOT NULL,
                        at INTEGER NOT NULL
                    )""");
        }
    }

    public <T> CompletableFuture<T> async(SqlCall<T> call) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return call.call(connection);
            } catch (SQLException e) {
                log.log(Level.WARNING, "Ошибка базы рангов", e);
                throw new IllegalStateException(e);
            }
        }, executor);
    }

    // ---------- журнал выдач ----------

    public CompletableFuture<Void> logHistory(UUID uuid, String name, String rank, int days, String source, String by) {
        return async(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO history(uuid, name, rank, days, source, by_name, at) VALUES (?,?,?,?,?,?,?)")) {
                ps.setString(1, uuid.toString());
                ps.setString(2, name);
                ps.setString(3, rank);
                ps.setInt(4, days);
                ps.setString(5, source);
                ps.setString(6, by);
                ps.setLong(7, System.currentTimeMillis());
                ps.executeUpdate();
            }
            return null;
        });
    }

    // ---------- подарки Чародеев ----------

    /** Сколько подарков игрок уже сделал в этом месяце (месяц — строка «2026-12»). */
    public CompletableFuture<List<GrantRow>> grantsOf(UUID granter, String month) {
        return async(c -> {
            List<GrantRow> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT granter_name, target_name, rank, at FROM grants WHERE granter=? AND month=? ORDER BY at")) {
                ps.setString(1, granter.toString());
                ps.setString(2, month);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(new GrantRow(rs.getString(1), rs.getString(2), rs.getString(3), rs.getLong(4)));
                    }
                }
            }
            return out;
        });
    }

    /**
     * Записать подарок, если лимит ещё не исчерпан. Проверка и запись — одной операцией в потоке базы,
     * так что два быстрых /grant подряд не обойдут лимит.
     */
    public CompletableFuture<Boolean> tryGrant(UUID granter, String granterName, UUID target, String targetName,
                                               String rank, String month, int limit) {
        return async(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM grants WHERE granter=? AND month=?")) {
                ps.setString(1, granter.toString());
                ps.setString(2, month);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) >= limit) {
                        return false;
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO grants(granter, granter_name, target, target_name, rank, month, at) VALUES (?,?,?,?,?,?,?)")) {
                ps.setString(1, granter.toString());
                ps.setString(2, granterName);
                ps.setString(3, target.toString());
                ps.setString(4, targetName);
                ps.setString(5, rank);
                ps.setString(6, month);
                ps.setLong(7, System.currentTimeMillis());
                ps.executeUpdate();
            }
            return true;
        });
    }

    /** Отменить запись подарка (если LuckPerms не смог выдать ранг). */
    public CompletableFuture<Void> undoLastGrant(UUID granter, String month) {
        return async(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM grants WHERE id=(SELECT MAX(id) FROM grants WHERE granter=? AND month=?)")) {
                ps.setString(1, granter.toString());
                ps.setString(2, month);
                ps.executeUpdate();
            }
            return null;
        });
    }

    // ---------- цвет ника ----------

    public CompletableFuture<Map<UUID, String>> loadColors() {
        return async(c -> {
            Map<UUID, String> out = new HashMap<>();
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT uuid, name_color FROM prefs WHERE name_color IS NOT NULL")) {
                while (rs.next()) {
                    try {
                        out.put(UUID.fromString(rs.getString(1)), rs.getString(2));
                    } catch (IllegalArgumentException ignored) {
                        // битая строка
                    }
                }
            }
            return out;
        });
    }

    public CompletableFuture<Void> saveColor(UUID uuid, String color) {
        return async(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO prefs(uuid, name_color) VALUES (?,?) ON CONFLICT(uuid) DO UPDATE SET name_color=excluded.name_color")) {
                ps.setString(1, uuid.toString());
                ps.setString(2, color);
                ps.executeUpdate();
            }
            return null;
        });
    }

    // ---------- сообщения тем, кто не в сети ----------

    public CompletableFuture<Void> notice(UUID uuid, String text) {
        return async(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO notices(uuid, text, at) VALUES (?,?,?)")) {
                ps.setString(1, uuid.toString());
                ps.setString(2, text);
                ps.setLong(3, System.currentTimeMillis());
                ps.executeUpdate();
            }
            return null;
        });
    }

    public CompletableFuture<List<String>> popNotices(UUID uuid) {
        return async(c -> {
            List<String> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT text FROM notices WHERE uuid=? ORDER BY id")) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(rs.getString(1));
                    }
                }
            }
            if (!out.isEmpty()) {
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM notices WHERE uuid=?")) {
                    ps.setString(1, uuid.toString());
                    ps.executeUpdate();
                }
            }
            return out;
        });
    }

    public void close() {
        executor.shutdown();
        try {
            executor.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            if (connection != null) {
                connection.close();
            }
        } catch (SQLException ignored) {
            // закрываемся
        }
    }
}
