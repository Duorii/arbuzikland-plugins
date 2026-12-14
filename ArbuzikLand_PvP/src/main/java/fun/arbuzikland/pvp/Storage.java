package fun.arbuzikland.pvp;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * База pvp.db (SQLite). Все запросы идут через один поток-очередь: записи не блокируют сервер,
 * а чтение после записи всегда видит свежие данные (очередь сохраняет порядок).
 */
public final class Storage {

    /** «Тело» игрока, вышедшего в бою. state: body — висит и ждёт; dead — рассыпалось, убить при входе. */
    public record Body(UUID id, String name, String world, double x, double y, double z, float yaw, float pitch,
                       long created, long expires, String state, byte[] items, int xpDrop, String opponent,
                       String skin, String skinSig) {
        public Body withState(String s) {
            return new Body(id, name, world, x, y, z, yaw, pitch, created, expires, s, items, xpDrop, opponent, skin, skinSig);
        }
    }

    private final Logger log;
    private final ExecutorService queue = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ArbuzikPvP-DB");
        t.setDaemon(true);
        return t;
    });
    private Connection db;

    public Storage(Logger log) {
        this.log = log;
    }

    public void open(File file) throws Exception {
        queue.submit(() -> {
            db = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
            try (Statement st = db.createStatement()) {
                st.execute("PRAGMA journal_mode=WAL");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS players (
                          uuid TEXT PRIMARY KEY,
                          name TEXT NOT NULL,
                          pvp INTEGER NOT NULL,
                          protect_ms INTEGER NOT NULL,
                          last_toggle INTEGER NOT NULL,
                          first_join INTEGER NOT NULL,
                          escapes INTEGER NOT NULL DEFAULT 0
                        )""");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS bodies (
                          uuid TEXT PRIMARY KEY,
                          name TEXT NOT NULL,
                          world TEXT NOT NULL,
                          x REAL, y REAL, z REAL, yaw REAL, pitch REAL,
                          created INTEGER NOT NULL,
                          expires INTEGER NOT NULL,
                          state TEXT NOT NULL,
                          items BLOB,
                          xp_drop INTEGER NOT NULL DEFAULT 0,
                          opponent TEXT,
                          skin TEXT,
                          skin_sig TEXT
                        )""");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS events (
                          id INTEGER PRIMARY KEY AUTOINCREMENT,
                          at INTEGER NOT NULL,
                          uuid TEXT NOT NULL,
                          name TEXT,
                          kind TEXT NOT NULL,
                          detail TEXT
                        )""");
                st.execute("CREATE INDEX IF NOT EXISTS events_uuid ON events(uuid, at)");
            }
            return null;
        }).get(30, TimeUnit.SECONDS);
    }

    public void close() {
        queue.shutdown();
        try {
            if (!queue.awaitTermination(10, TimeUnit.SECONDS)) {
                log.warning("База PvP не успела записать всё за 10 секунд.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            if (db != null) db.close();
        } catch (SQLException e) {
            log.log(Level.WARNING, "Не удалось закрыть pvp.db", e);
        }
    }

    // ================================================================= игроки

    /** Прочитать игрока (блокирует вызывающий поток; звать из асинхронного входа). null — новичок. */
    public PlayerData loadPlayer(UUID id) {
        try {
            return queue.submit(() -> {
                try (PreparedStatement ps = db.prepareStatement("SELECT * FROM players WHERE uuid=?")) {
                    ps.setString(1, id.toString());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) return null;
                        return new PlayerData(id, rs.getString("name"), rs.getInt("pvp") != 0, rs.getLong("protect_ms"),
                                rs.getLong("last_toggle"), rs.getLong("first_join"), rs.getInt("escapes"));
                    }
                }
            }).get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.log(Level.SEVERE, "Не удалось прочитать PvP-данные " + id, e);
            return null;
        }
    }

    public void savePlayer(PlayerData live) {
        PlayerData d = live.copy();
        run(() -> {
            try (PreparedStatement ps = db.prepareStatement("""
                    INSERT INTO players(uuid,name,pvp,protect_ms,last_toggle,first_join,escapes) VALUES(?,?,?,?,?,?,?)
                    ON CONFLICT(uuid) DO UPDATE SET name=excluded.name, pvp=excluded.pvp, protect_ms=excluded.protect_ms,
                      last_toggle=excluded.last_toggle, escapes=excluded.escapes""")) {
                ps.setString(1, d.id.toString());
                ps.setString(2, d.name);
                ps.setInt(3, d.pvp ? 1 : 0);
                ps.setLong(4, d.protectLeftMs);
                ps.setLong(5, d.lastToggleMs);
                ps.setLong(6, d.firstJoinMs);
                ps.setInt(7, d.escapes);
                ps.executeUpdate();
            }
        });
    }

    /** UUID по нику из базы (для /pvp admin над игроком не в сети). */
    public UUID findByName(String name) {
        try {
            return queue.submit(() -> {
                try (PreparedStatement ps = db.prepareStatement("SELECT uuid FROM players WHERE lower(name)=lower(?)")) {
                    ps.setString(1, name);
                    try (ResultSet rs = ps.executeQuery()) {
                        return rs.next() ? UUID.fromString(rs.getString(1)) : null;
                    }
                }
            }).get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            return null;
        }
    }

    // ================================================================= тела

    public List<Body> loadBodies() {
        try {
            return queue.submit(() -> {
                List<Body> out = new ArrayList<>();
                try (Statement st = db.createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM bodies")) {
                    while (rs.next()) {
                        out.add(new Body(UUID.fromString(rs.getString("uuid")), rs.getString("name"), rs.getString("world"),
                                rs.getDouble("x"), rs.getDouble("y"), rs.getDouble("z"), rs.getFloat("yaw"), rs.getFloat("pitch"),
                                rs.getLong("created"), rs.getLong("expires"), rs.getString("state"), rs.getBytes("items"),
                                rs.getInt("xp_drop"), rs.getString("opponent"), rs.getString("skin"), rs.getString("skin_sig")));
                    }
                }
                return out;
            }).get(30, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.log(Level.SEVERE, "Не удалось прочитать тела из pvp.db", e);
            return List.of();
        }
    }

    public void saveBody(Body b) {
        run(() -> {
            try (PreparedStatement ps = db.prepareStatement("""
                    INSERT OR REPLACE INTO bodies(uuid,name,world,x,y,z,yaw,pitch,created,expires,state,items,xp_drop,opponent,skin,skin_sig)
                    VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""")) {
                ps.setString(1, b.id().toString());
                ps.setString(2, b.name());
                ps.setString(3, b.world());
                ps.setDouble(4, b.x());
                ps.setDouble(5, b.y());
                ps.setDouble(6, b.z());
                ps.setFloat(7, b.yaw());
                ps.setFloat(8, b.pitch());
                ps.setLong(9, b.created());
                ps.setLong(10, b.expires());
                ps.setString(11, b.state());
                ps.setBytes(12, b.items());
                ps.setInt(13, b.xpDrop());
                ps.setString(14, b.opponent());
                ps.setString(15, b.skin());
                ps.setString(16, b.skinSig());
                ps.executeUpdate();
            }
        });
    }

    public void deleteBody(UUID id) {
        run(() -> {
            try (PreparedStatement ps = db.prepareStatement("DELETE FROM bodies WHERE uuid=?")) {
                ps.setString(1, id.toString());
                ps.executeUpdate();
            }
        });
    }

    // ================================================================= журнал

    /** Журнал для админов: переключения PvP, выходы в бою, рассыпавшиеся тела. */
    public void event(UUID id, String name, String kind, String detail) {
        long at = System.currentTimeMillis();
        run(() -> {
            try (PreparedStatement ps = db.prepareStatement("INSERT INTO events(at,uuid,name,kind,detail) VALUES(?,?,?,?,?)")) {
                ps.setLong(1, at);
                ps.setString(2, id.toString());
                ps.setString(3, name);
                ps.setString(4, kind);
                ps.setString(5, detail);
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
                log.log(Level.SEVERE, "Ошибка pvp.db", e);
            }
        });
    }
}
