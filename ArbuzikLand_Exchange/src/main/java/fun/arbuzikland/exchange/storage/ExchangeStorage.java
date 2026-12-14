package fun.arbuzikland.exchange.storage;

import fun.arbuzikland.exchange.model.Order;
import fun.arbuzikland.exchange.model.OrderType;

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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * База биржи (plugins/ArbuzikLand_Exchange/exchange.db, SQLite).
 * Правда живёт в памяти ({@code ExchangeService}), сюда изменения пишутся по очереди в своём потоке.
 * При старте заявки читаются один раз. История сделок — для админов и будущей статистики курса.
 */
public final class ExchangeStorage {

    @FunctionalInterface
    public interface SqlTask {
        void run(Connection c) throws SQLException;
    }

    public record Loaded(List<Order> orders, long maxId) {}

    private final File file;
    private final Logger log;
    private final ExecutorService executor;
    private Connection connection;

    public ExchangeStorage(File file, Logger log) {
        this.file = file;
        this.log = log;
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "ArbuzikExchange-DB");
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
                    CREATE TABLE IF NOT EXISTS orders (
                        id INTEGER PRIMARY KEY,
                        owner TEXT NOT NULL,
                        owner_name TEXT NOT NULL,
                        type TEXT NOT NULL,
                        rate INTEGER NOT NULL,
                        total INTEGER NOT NULL,
                        amount_left INTEGER NOT NULL,
                        created_at INTEGER NOT NULL,
                        expires_at INTEGER NOT NULL
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS deals (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        order_id INTEGER NOT NULL,
                        type TEXT NOT NULL,
                        maker TEXT NOT NULL,
                        maker_name TEXT NOT NULL,
                        taker TEXT NOT NULL,
                        taker_name TEXT NOT NULL,
                        qty INTEGER NOT NULL,
                        rate INTEGER NOT NULL,
                        fee INTEGER NOT NULL,
                        at INTEGER NOT NULL
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS deals_at ON deals(at)");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS notices (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        uuid TEXT NOT NULL,
                        text TEXT NOT NULL,
                        at INTEGER NOT NULL
                    )""");
        }
    }

    public Loaded loadAll() throws SQLException {
        List<Order> out = new ArrayList<>();
        long max = 0;
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, owner, owner_name, type, rate, total, amount_left, created_at, expires_at FROM orders")) {
            while (rs.next()) {
                long id = rs.getLong(1);
                max = Math.max(max, id);
                try {
                    out.add(new Order(id, UUID.fromString(rs.getString(2)), rs.getString(3), OrderType.valueOf(rs.getString(4)),
                            rs.getLong(5), rs.getInt(6), rs.getInt(7), rs.getLong(8), rs.getLong(9)));
                } catch (IllegalArgumentException e) {
                    log.warning("Пропущена битая заявка #" + id);
                }
            }
        }
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT MAX(order_id) FROM deals")) {
            if (rs.next()) {
                max = Math.max(max, rs.getLong(1));
            }
        }
        return new Loaded(out, max);
    }

    private void queue(SqlTask task) {
        executor.execute(() -> {
            try {
                task.run(connection);
            } catch (SQLException e) {
                log.log(Level.WARNING, "Ошибка базы биржи", e);
            }
        });
    }

    public void insert(Order o) {
        queue(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO orders(id, owner, owner_name, type, rate, total, amount_left, created_at, expires_at) VALUES (?,?,?,?,?,?,?,?,?)")) {
                ps.setLong(1, o.id());
                ps.setString(2, o.owner().toString());
                ps.setString(3, o.ownerName());
                ps.setString(4, o.type().name());
                ps.setLong(5, o.rate());
                ps.setInt(6, o.total());
                ps.setInt(7, o.left());
                ps.setLong(8, o.createdAt());
                ps.setLong(9, o.expiresAt());
                ps.executeUpdate();
            }
        });
    }

    public void updateLeft(long id, int left) {
        queue(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE orders SET amount_left=? WHERE id=?")) {
                ps.setInt(1, left);
                ps.setLong(2, id);
                ps.executeUpdate();
            }
        });
    }

    public void delete(long id) {
        queue(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM orders WHERE id=?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
        });
    }

    public void deal(Order o, UUID taker, String takerName, int qty, long fee) {
        long at = System.currentTimeMillis();
        queue(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO deals(order_id, type, maker, maker_name, taker, taker_name, qty, rate, fee, at) VALUES (?,?,?,?,?,?,?,?,?,?)")) {
                ps.setLong(1, o.id());
                ps.setString(2, o.type().name());
                ps.setString(3, o.owner().toString());
                ps.setString(4, o.ownerName());
                ps.setString(5, taker.toString());
                ps.setString(6, takerName);
                ps.setInt(7, qty);
                ps.setLong(8, o.rate());
                ps.setLong(9, fee);
                ps.setLong(10, at);
                ps.executeUpdate();
            }
        });
    }

    public void notice(UUID uuid, String text) {
        long at = System.currentTimeMillis();
        queue(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO notices(uuid, text, at) VALUES (?,?,?)")) {
                ps.setString(1, uuid.toString());
                ps.setString(2, text);
                ps.setLong(3, at);
                ps.executeUpdate();
            }
        });
    }

    public CompletableFuture<List<String>> popNotices(UUID uuid) {
        CompletableFuture<List<String>> f = new CompletableFuture<>();
        executor.execute(() -> {
            List<String> out = new ArrayList<>();
            try {
                try (PreparedStatement ps = connection.prepareStatement("SELECT text FROM notices WHERE uuid=? ORDER BY id")) {
                    ps.setString(1, uuid.toString());
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            out.add(rs.getString(1));
                        }
                    }
                }
                if (!out.isEmpty()) {
                    try (PreparedStatement ps = connection.prepareStatement("DELETE FROM notices WHERE uuid=?")) {
                        ps.setString(1, uuid.toString());
                        ps.executeUpdate();
                    }
                }
            } catch (SQLException e) {
                log.log(Level.WARNING, "Ошибка базы биржи", e);
            }
            f.complete(out);
        });
        return f;
    }

    /** Средний курс сделок за последние сутки (для подсказки при создании заявки). 0 — сделок не было. */
    public CompletableFuture<Long> averageRate(long sinceMillis) {
        CompletableFuture<Long> f = new CompletableFuture<>();
        executor.execute(() -> {
            long avg = 0;
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT SUM(qty * rate), SUM(qty) FROM deals WHERE at >= ?")) {
                ps.setLong(1, sinceMillis);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getLong(2) > 0) {
                        avg = Math.round((double) rs.getLong(1) / rs.getLong(2));
                    }
                }
            } catch (SQLException e) {
                log.log(Level.WARNING, "Ошибка базы биржи", e);
            }
            f.complete(avg);
        });
        return f;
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
