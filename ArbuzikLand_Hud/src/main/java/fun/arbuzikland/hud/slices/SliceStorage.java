package fun.arbuzikland.hud.slices;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * SQL для ломтиков. Ломтики — донат-валюта, живут в базе плагина, а не в мире, поэтому переживают вайпы.
 * Методы вызываются только из потока базы (через Database.run/tx).
 */
public final class SliceStorage {

    /** Результат операции: ok=false — не хватило ломтиков, balance — баланс после (или текущий). */
    public record Result(boolean ok, long balance) {
    }

    public record TopEntry(String name, long amount) {
    }

    private SliceStorage() {
    }

    public static void createTables(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS slices (
                      uuid    TEXT PRIMARY KEY,
                      name    TEXT NOT NULL,
                      amount  INTEGER NOT NULL DEFAULT 0 CHECK (amount >= 0)
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS slice_log (
                      id      INTEGER PRIMARY KEY AUTOINCREMENT,
                      time    INTEGER NOT NULL,
                      uuid    TEXT NOT NULL,
                      name    TEXT NOT NULL,
                      delta   INTEGER NOT NULL,
                      balance INTEGER NOT NULL,
                      source  TEXT NOT NULL,
                      reason  TEXT
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS slice_log_uuid ON slice_log(uuid)");
        }
    }

    /** Баланс игрока; если записи нет — создаём со стартовой суммой. */
    public static long load(Connection c, UUID uuid, String name, long startAmount) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO slices(uuid, name, amount) VALUES(?, ?, ?) "
                        + "ON CONFLICT(uuid) DO UPDATE SET name = excluded.name")) {
            ps.setString(1, uuid.toString());
            ps.setString(2, name);
            ps.setLong(3, Math.max(0, startAmount));
            ps.executeUpdate();
        }
        return balance(c, uuid);
    }

    public static long balance(Connection c, UUID uuid) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT amount FROM slices WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }

    /** Изменить баланс на delta. Вызывать внутри транзакции. Не хватает — ok=false и ничего не меняется. */
    public static Result change(Connection c, UUID uuid, String name, long delta, String source, String reason)
            throws SQLException {
        ensureRow(c, uuid, name);
        long before = balance(c, uuid);
        long after = before + delta;
        if (after < 0) {
            return new Result(false, before);
        }
        try (PreparedStatement ps = c.prepareStatement("UPDATE slices SET amount = ? WHERE uuid = ?")) {
            ps.setLong(1, after);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        }
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO slice_log(time, uuid, name, delta, balance, source, reason) VALUES(?, ?, ?, ?, ?, ?, ?)")) {
            ps.setLong(1, System.currentTimeMillis());
            ps.setString(2, uuid.toString());
            ps.setString(3, name);
            ps.setLong(4, delta);
            ps.setLong(5, after);
            ps.setString(6, source);
            ps.setString(7, reason);
            ps.executeUpdate();
        }
        return new Result(true, after);
    }

    public static Result set(Connection c, UUID uuid, String name, long amount, String source, String reason)
            throws SQLException {
        ensureRow(c, uuid, name);
        return change(c, uuid, name, Math.max(0, amount) - balance(c, uuid), source, reason);
    }

    public static List<TopEntry> top(Connection c, int limit) throws SQLException {
        List<TopEntry> list = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT name, amount FROM slices WHERE amount > 0 ORDER BY amount DESC LIMIT ?")) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new TopEntry(rs.getString(1), rs.getLong(2)));
                }
            }
        }
        return list;
    }

    private static void ensureRow(Connection c, UUID uuid, String name) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO slices(uuid, name, amount) VALUES(?, ?, 0) "
                        + "ON CONFLICT(uuid) DO UPDATE SET name = excluded.name")) {
            ps.setString(1, uuid.toString());
            ps.setString(2, name);
            ps.executeUpdate();
        }
    }
}
