package fun.arbuzikland.moderation.storage;

import fun.arbuzikland.moderation.config.PunishType;
import fun.arbuzikland.moderation.model.CheckRecord;
import fun.arbuzikland.moderation.model.CheckResult;
import fun.arbuzikland.moderation.model.Punishment;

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
 * База модерации: plugins/ArbuzikLand_Moderation/moderation.db (SQLite).
 *
 * Все записи и запросы идут по очереди в отдельном потоке — главный поток диск не ждёт.
 * Номера наказаний и проверок раздаёт сервис из памяти (максимум читается при старте),
 * поэтому номер известен сразу и попадает на экран бана.
 * Таблицы: punishments — баны, муты и кики; checks — проверки на читы; check_log — что происходило на проверке.
 */
public final class ModStorage {

    @FunctionalInterface
    public interface SqlTask {
        void run(Connection c) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlQuery<T> {
        T run(Connection c) throws SQLException;
    }

    public record Loaded(List<Punishment> active, long maxPunishmentId, long maxCheckId) {}

    private final File file;
    private final Logger log;
    private final ExecutorService executor;
    private Connection connection;

    public ModStorage(File file, Logger log) {
        this.file = file;
        this.log = log;
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "ArbuzikModeration-DB");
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
            st.execute("PRAGMA synchronous=NORMAL");
            st.execute("PRAGMA busy_timeout=5000");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS punishments (
                        id INTEGER PRIMARY KEY,
                        type TEXT NOT NULL,
                        target TEXT NOT NULL,
                        target_name TEXT NOT NULL,
                        rule_id TEXT,
                        reason TEXT NOT NULL,
                        note TEXT,
                        staff TEXT,
                        staff_name TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        expires_at INTEGER NOT NULL,
                        removed_at INTEGER NOT NULL DEFAULT 0,
                        removed_by TEXT,
                        removed_reason TEXT
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS idx_pun_target ON punishments(target)");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS checks (
                        id INTEGER PRIMARY KEY,
                        target TEXT NOT NULL,
                        target_name TEXT NOT NULL,
                        staff TEXT,
                        staff_name TEXT NOT NULL,
                        started_at INTEGER NOT NULL,
                        ended_at INTEGER NOT NULL DEFAULT 0,
                        code TEXT,
                        result TEXT NOT NULL
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS idx_checks_target ON checks(target)");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS check_log (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        check_id INTEGER NOT NULL,
                        at INTEGER NOT NULL,
                        who TEXT NOT NULL,
                        event TEXT NOT NULL
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS idx_check_log ON check_log(check_id)");
            // разбан/размут, купленный на сайте: раз за сезон; refund — выполнить нельзя, деньги вернуть
            st.execute("""
                    CREATE TABLE IF NOT EXISTS buyouts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        order_id TEXT UNIQUE,
                        target TEXT,
                        target_name TEXT NOT NULL,
                        type TEXT NOT NULL,
                        punishment_id INTEGER,
                        season TEXT NOT NULL,
                        status TEXT NOT NULL,
                        note TEXT,
                        at INTEGER NOT NULL
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS idx_buyouts_target ON buyouts(target, season)");
            // проверки, которые шли во время падения сервера, — закрываем
            st.execute("UPDATE checks SET result='CANCELLED', ended_at=started_at WHERE result='RUNNING'");
        }
    }

    /** Действующие баны и муты (снятые и истёкшие не нужны в памяти). */
    public Loaded load(long now) throws SQLException {
        List<Punishment> active = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT * FROM punishments WHERE removed_at=0 AND type IN ('BAN','MUTE') AND (expires_at=-1 OR expires_at>?)")) {
            ps.setLong(1, now);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    active.add(read(rs));
                }
            }
        }
        long maxP;
        long maxC;
        try (Statement st = connection.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id),0) FROM punishments")) {
                maxP = rs.next() ? rs.getLong(1) : 0;
            }
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id),0) FROM checks")) {
                maxC = rs.next() ? rs.getLong(1) : 0;
            }
        }
        return new Loaded(active, maxP, maxC);
    }

    // ---------------------------------------------------------------- запись

    public void insert(Punishment p) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO punishments (id,type,target,target_name,rule_id,reason,note,staff,staff_name,created_at,
                    expires_at,removed_at,removed_by,removed_reason) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)""")) {
                ps.setLong(1, p.id());
                ps.setString(2, p.type().name());
                ps.setString(3, p.target().toString());
                ps.setString(4, p.targetName());
                ps.setString(5, p.ruleId());
                ps.setString(6, p.reason());
                ps.setString(7, p.note());
                ps.setString(8, p.staff() == null ? null : p.staff().toString());
                ps.setString(9, p.staffName());
                ps.setLong(10, p.createdAt());
                ps.setLong(11, p.expiresAt());
                ps.setLong(12, p.removedAt());
                ps.setString(13, p.removedBy());
                ps.setString(14, p.removedReason());
                ps.executeUpdate();
            }
        });
    }

    public void markRemoved(long id, long at, String by, String why) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE punishments SET removed_at=?, removed_by=?, removed_reason=? WHERE id=?")) {
                ps.setLong(1, at);
                ps.setString(2, by);
                ps.setString(3, why);
                ps.setLong(4, id);
                ps.executeUpdate();
            }
        });
    }

    public void insertCheck(long id, UUID target, String targetName, UUID staff, String staffName, long at) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO checks (id,target,target_name,staff,staff_name,started_at,result) VALUES (?,?,?,?,?,?,'RUNNING')")) {
                ps.setLong(1, id);
                ps.setString(2, target.toString());
                ps.setString(3, targetName);
                ps.setString(4, staff == null ? null : staff.toString());
                ps.setString(5, staffName);
                ps.setLong(6, at);
                ps.executeUpdate();
            }
        });
    }

    public void finishCheck(long id, long at, String code, CheckResult result) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE checks SET ended_at=?, code=?, result=? WHERE id=?")) {
                ps.setLong(1, at);
                ps.setString(2, code);
                ps.setString(3, result.name());
                ps.setLong(4, id);
                ps.executeUpdate();
            }
        });
    }

    public void logCheck(long checkId, long at, String who, String event) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO check_log (check_id,at,who,event) VALUES (?,?,?,?)")) {
                ps.setLong(1, checkId);
                ps.setLong(2, at);
                ps.setString(3, who);
                ps.setString(4, event);
                ps.executeUpdate();
            }
        });
    }

    // ---------------------------------------------------------------- чтение (в потоке базы)

    /** Вся история игрока, новые сверху. */
    public CompletableFuture<List<Punishment>> history(UUID target, int limit) {
        return query(c -> {
            List<Punishment> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT * FROM punishments WHERE target=? ORDER BY id DESC LIMIT ?")) {
                ps.setString(1, target.toString());
                ps.setInt(2, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(read(rs));
                    }
                }
            }
            return out;
        });
    }

    /** Сколько раз игрок наказан по каждому пункту (для подсказки срока). */
    public CompletableFuture<Map<String, Integer>> ruleCounts(UUID target) {
        return query(c -> {
            Map<String, Integer> out = new HashMap<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT rule_id, COUNT(*) FROM punishments WHERE target=? AND rule_id IS NOT NULL "
                            + "AND (removed_reason IS NULL OR removed_reason NOT LIKE 'ошибка%') GROUP BY rule_id")) {
                ps.setString(1, target.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.put(rs.getString(1), rs.getInt(2));
                    }
                }
            }
            return out;
        });
    }

    public CompletableFuture<List<CheckRecord>> checks(UUID target, int limit) {
        return query(c -> {
            List<CheckRecord> out = new ArrayList<>();
            String sql = target == null
                    ? "SELECT * FROM checks ORDER BY id DESC LIMIT ?"
                    : "SELECT * FROM checks WHERE target=? ORDER BY id DESC LIMIT ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int i = 1;
                if (target != null) {
                    ps.setString(i++, target.toString());
                }
                ps.setInt(i, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        CheckResult r;
                        try {
                            r = CheckResult.valueOf(rs.getString("result"));
                        } catch (IllegalArgumentException e) {
                            r = CheckResult.CANCELLED;
                        }
                        out.add(new CheckRecord(rs.getLong("id"), UUID.fromString(rs.getString("target")),
                                rs.getString("target_name"), rs.getString("staff_name"), rs.getLong("started_at"),
                                rs.getLong("ended_at"), rs.getString("code"), r));
                    }
                }
            }
            return out;
        });
    }

    public CompletableFuture<List<String>> checkLog(long checkId) {
        return query(c -> {
            List<String> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT at, who, event FROM check_log WHERE check_id=? ORDER BY id")) {
                ps.setLong(1, checkId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(rs.getLong(1) + "\t" + rs.getString(2) + "\t" + rs.getString(3));
                    }
                }
            }
            return out;
        });
    }

    // ---------------------------------------------------------------- выкуп наказаний

    public record BuyoutRow(String order, String targetName, String type, long punishmentId, String status, String note, long at) {}

    /** Был ли уже такой заказ (повтор команды от магазина). */
    public CompletableFuture<Boolean> buyoutOrderSeen(String order) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM buyouts WHERE order_id=?")) {
                ps.setString(1, order);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    /** Сколько раз игрок уже выкупал наказание в этом сезоне. */
    public CompletableFuture<Integer> buyoutsInSeason(UUID target, String season) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM buyouts WHERE target=? AND season=? AND status='done'")) {
                ps.setString(1, target.toString());
                ps.setString(2, season);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    public void insertBuyout(String order, UUID target, String targetName, PunishType type, long punishmentId,
                             String season, String status, String note) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT OR IGNORE INTO buyouts(order_id, target, target_name, type, punishment_id, season, status, note, at)"
                            + " VALUES (?,?,?,?,?,?,?,?,?)")) {
                ps.setString(1, order);
                ps.setString(2, target == null ? null : target.toString());
                ps.setString(3, targetName);
                ps.setString(4, type.name());
                ps.setLong(5, punishmentId);
                ps.setString(6, season);
                ps.setString(7, status);
                ps.setString(8, note);
                ps.setLong(9, System.currentTimeMillis());
                ps.executeUpdate();
            }
        });
    }

    public CompletableFuture<List<BuyoutRow>> buyouts(String status, int limit) {
        return query(c -> {
            List<BuyoutRow> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT order_id, target_name, type, punishment_id, status, note, at FROM buyouts WHERE status=? ORDER BY id DESC LIMIT ?")) {
                ps.setString(1, status);
                ps.setInt(2, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(new BuyoutRow(rs.getString(1), rs.getString(2), rs.getString(3), rs.getLong(4),
                                rs.getString(5), rs.getString(6), rs.getLong(7)));
                    }
                }
            }
            return out;
        });
    }

    /** UUID и последний ник игрока, которого когда-либо наказывали или проверяли (для офлайн-команд). */
    public CompletableFuture<Map.Entry<UUID, String>> findByName(String name) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT target, target_name FROM punishments WHERE target_name=? COLLATE NOCASE ORDER BY id DESC LIMIT 1")) {
                ps.setString(1, name);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Map.entry(UUID.fromString(rs.getString(1)), rs.getString(2));
                    }
                }
            }
            return null;
        });
    }

    private static Punishment read(ResultSet rs) throws SQLException {
        String staff = rs.getString("staff");
        return new Punishment(
                rs.getLong("id"),
                PunishType.valueOf(rs.getString("type")),
                UUID.fromString(rs.getString("target")),
                rs.getString("target_name"),
                rs.getString("rule_id"),
                rs.getString("reason"),
                rs.getString("note"),
                staff == null ? null : UUID.fromString(staff),
                rs.getString("staff_name"),
                rs.getLong("created_at"),
                rs.getLong("expires_at"),
                rs.getLong("removed_at"),
                rs.getString("removed_by"),
                rs.getString("removed_reason"));
    }

    // ---------------------------------------------------------------- поток

    private void write(SqlTask task) {
        if (executor.isShutdown()) {
            return;
        }
        executor.execute(() -> {
            try {
                task.run(connection);
            } catch (SQLException e) {
                log.log(Level.SEVERE, "Ошибка записи в базу модерации", e);
            }
        });
    }

    private <T> CompletableFuture<T> query(SqlQuery<T> q) {
        CompletableFuture<T> f = new CompletableFuture<>();
        if (executor.isShutdown()) {
            f.completeExceptionally(new IllegalStateException("база закрыта"));
            return f;
        }
        executor.execute(() -> {
            try {
                f.complete(q.run(connection));
            } catch (Exception e) {
                f.completeExceptionally(e);
            }
        });
        return f;
    }

    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                log.warning("База модерации не успела дописать всё за 10 секунд");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            if (connection != null) {
                connection.close();
            }
        } catch (SQLException e) {
            log.log(Level.WARNING, "Не закрыть базу модерации", e);
        }
    }
}
