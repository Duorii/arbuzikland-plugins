package fun.arbuzikland.claims;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * claims.db (SQLite): кто создал приват (его нельзя выгнать или разжаловать из меню) и журнал
 * действий в меню — кто кого добавил, удалил, повысил, что переименовали и где включили PvP.
 * Сами регионы, владельцы и флаги хранит WorldGuard. Запись — в отдельном потоке.
 */
final class ClaimsDb {
    private final Logger log;
    private final ExecutorService queue = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ArbuzikClaims-DB");
        t.setDaemon(true);
        return t;
    });
    /** «мир:id региона» → создатель. Таблица маленькая — держим в памяти целиком. */
    private final Map<String, UUID> creators = new ConcurrentHashMap<>();
    private Connection db;

    ClaimsDb(Logger log) {
        this.log = log;
    }

    void open(File file) throws Exception {
        queue.submit(() -> {
            db = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
            try (Statement st = db.createStatement()) {
                st.execute("PRAGMA journal_mode=WAL");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS regions (
                          world TEXT NOT NULL,
                          region TEXT NOT NULL,
                          creator TEXT NOT NULL,
                          created INTEGER NOT NULL,
                          PRIMARY KEY (world, region)
                        )""");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS actions (
                          id INTEGER PRIMARY KEY AUTOINCREMENT,
                          at INTEGER NOT NULL,
                          world TEXT NOT NULL,
                          region TEXT NOT NULL,
                          actor TEXT NOT NULL,
                          action TEXT NOT NULL,
                          target TEXT
                        )""");
                st.execute("CREATE INDEX IF NOT EXISTS actions_region ON actions(world, region, at)");
                try (ResultSet rs = st.executeQuery("SELECT world, region, creator FROM regions")) {
                    while (rs.next()) {
                        creators.put(rs.getString(1) + ':' + rs.getString(2), UUID.fromString(rs.getString(3)));
                    }
                }
            }
            return null;
        }).get(30, TimeUnit.SECONDS);
    }

    void close() {
        queue.shutdown();
        try {
            queue.awaitTermination(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            if (db != null) db.close();
        } catch (SQLException e) {
            log.log(Level.WARNING, "Не удалось закрыть claims.db", e);
        }
    }

    UUID creator(String world, String region) {
        return creators.get(world + ':' + region);
    }

    void setCreator(String world, String region, UUID creator) {
        if (creators.putIfAbsent(world + ':' + region, creator) != null) return;
        long now = System.currentTimeMillis();
        run(() -> {
            try (PreparedStatement ps = db.prepareStatement("INSERT OR IGNORE INTO regions(world,region,creator,created) VALUES(?,?,?,?)")) {
                ps.setString(1, world);
                ps.setString(2, region);
                ps.setString(3, creator.toString());
                ps.setLong(4, now);
                ps.executeUpdate();
            }
        });
    }

    void forget(String world, String region) {
        creators.remove(world + ':' + region);
        run(() -> {
            try (PreparedStatement ps = db.prepareStatement("DELETE FROM regions WHERE world=? AND region=?")) {
                ps.setString(1, world);
                ps.setString(2, region);
                ps.executeUpdate();
            }
        });
    }

    void action(String world, String region, UUID actor, String action, String target) {
        long now = System.currentTimeMillis();
        run(() -> {
            try (PreparedStatement ps = db.prepareStatement("INSERT INTO actions(at,world,region,actor,action,target) VALUES(?,?,?,?,?,?)")) {
                ps.setLong(1, now);
                ps.setString(2, world);
                ps.setString(3, region);
                ps.setString(4, actor.toString());
                ps.setString(5, action);
                ps.setString(6, target);
                ps.executeUpdate();
            }
        });
    }

    @FunctionalInterface
    private interface Sql {
        void run() throws SQLException;
    }

    private void run(Sql sql) {
        if (queue.isShutdown()) return;
        queue.execute(() -> {
            try {
                sql.run();
            } catch (SQLException e) {
                log.log(Level.SEVERE, "Ошибка claims.db", e);
            }
        });
    }
}
