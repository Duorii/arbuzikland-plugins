package fun.arbuzikland.exchange.storage;

import fun.arbuzikland.exchange.model.Order;
import fun.arbuzikland.exchange.model.Payout;
import fun.arbuzikland.exchange.model.Side;
import fun.arbuzikland.exchange.model.Trade;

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
 * База биржи: plugins/ArbuzikLand_Exchange/exchange.db (SQLite).
 *
 * Правда живёт в памяти ({@code ExchangeService}), а сюда каждое изменение пишется по очереди
 * в отдельном потоке — главный поток никогда не ждёт диск. При старте всё читается один раз.
 * Таблицы: orders — заявки на бирже; trades — все сделки (история курса);
 * payouts — выплаты, которые ждут игрока; log — журнал всех движений денег (для разбора спорных случаев).
 */
public final class ExchangeStorage {

    @FunctionalInterface
    public interface SqlTask {
        void run(Connection c) throws SQLException;
    }

    public record Loaded(List<Order> orders, List<Payout> payouts, List<Trade> recentTrades,
                         long maxOrderId, long maxPayoutId) {}

    /** Сколько последних сделок держать в памяти для «Курса ломтика». */
    public static final int RECENT_TRADES = 200;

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
            st.execute("PRAGMA synchronous=NORMAL");
            st.execute("PRAGMA busy_timeout=5000");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS orders (
                        id INTEGER PRIMARY KEY,
                        owner TEXT NOT NULL,
                        owner_name TEXT NOT NULL,
                        side TEXT NOT NULL,
                        rate INTEGER NOT NULL,
                        amount INTEGER NOT NULL,
                        remaining INTEGER NOT NULL,
                        created_at INTEGER NOT NULL,
                        expires_at INTEGER NOT NULL
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS trades (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        order_id INTEGER NOT NULL,
                        side TEXT NOT NULL,
                        maker TEXT NOT NULL,
                        maker_name TEXT NOT NULL,
                        taker TEXT NOT NULL,
                        taker_name TEXT NOT NULL,
                        amount INTEGER NOT NULL,
                        rate INTEGER NOT NULL,
                        fee INTEGER NOT NULL,
                        at INTEGER NOT NULL
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS payouts (
                        id INTEGER PRIMARY KEY,
                        owner TEXT NOT NULL,
                        coins INTEGER NOT NULL,
                        slices INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        created_at INTEGER NOT NULL
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS log (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        player TEXT NOT NULL,
                        action TEXT NOT NULL,
                        order_id INTEGER,
                        coins INTEGER NOT NULL,
                        slices INTEGER NOT NULL,
                        at INTEGER NOT NULL
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS trades_at ON trades(at)");
            st.execute("CREATE INDEX IF NOT EXISTS log_player ON log(player)");
        }
    }

    /** Прочитать всё при старте (синхронно, до регистрации событий). */
    public Loaded loadAll() throws SQLException {
        List<Order> orders = new ArrayList<>();
        List<Payout> payouts = new ArrayList<>();
        List<Trade> trades = new ArrayList<>();
        long maxOrder = 0;
        long maxPayout = 0;
        try (Statement st = connection.createStatement()) {
            try (ResultSet rs = st.executeQuery(
                    "SELECT id, owner, owner_name, side, rate, amount, remaining, created_at, expires_at FROM orders")) {
                while (rs.next()) {
                    long id = rs.getLong(1);
                    maxOrder = Math.max(maxOrder, id);
                    Side side;
                    try {
                        side = Side.valueOf(rs.getString(4));
                    } catch (IllegalArgumentException e) {
                        log.warning("Заявка " + id + ": непонятная сторона " + rs.getString(4) + ", пропущена.");
                        continue;
                    }
                    orders.add(new Order(id, UUID.fromString(rs.getString(2)), rs.getString(3), side,
                            rs.getLong(5), rs.getInt(6), rs.getInt(7), rs.getLong(8), rs.getLong(9)));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT id, owner, coins, slices, note, created_at FROM payouts ORDER BY id")) {
                while (rs.next()) {
                    long id = rs.getLong(1);
                    maxPayout = Math.max(maxPayout, id);
                    payouts.add(new Payout(id, UUID.fromString(rs.getString(2)), rs.getLong(3), rs.getInt(4),
                            rs.getString(5), rs.getLong(6)));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT order_id, side, maker, maker_name, taker, taker_name, amount, rate, fee, at "
                    + "FROM trades ORDER BY id DESC LIMIT " + RECENT_TRADES)) {
                while (rs.next()) {
                    trades.add(new Trade(rs.getLong(1), Side.valueOf(rs.getString(2)), UUID.fromString(rs.getString(3)),
                            rs.getString(4), UUID.fromString(rs.getString(5)), rs.getString(6), rs.getInt(7),
                            rs.getLong(8), rs.getLong(9), rs.getLong(10)));
                }
            }
        }
        return new Loaded(orders, payouts, trades, maxOrder, maxPayout);
    }

    // ---------- запись (в очереди, вне главного потока) ----------

    public void insertOrder(Order o) {
        submit(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO orders (id, owner, owner_name, side, rate, amount, remaining, created_at, expires_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setLong(1, o.id());
                ps.setString(2, o.owner().toString());
                ps.setString(3, o.ownerName());
                ps.setString(4, o.side().name());
                ps.setLong(5, o.rate());
                ps.setInt(6, o.amount());
                ps.setInt(7, o.remaining());
                ps.setLong(8, o.createdAt());
                ps.setLong(9, o.expiresAt());
                ps.executeUpdate();
            }
        });
    }

    public void updateRemaining(long orderId, int remaining) {
        submit(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE orders SET remaining = ? WHERE id = ?")) {
                ps.setInt(1, remaining);
                ps.setLong(2, orderId);
                ps.executeUpdate();
            }
        });
    }

    public void deleteOrder(long orderId) {
        submit(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM orders WHERE id = ?")) {
                ps.setLong(1, orderId);
                ps.executeUpdate();
            }
        });
    }

    public void insertTrade(Trade t) {
        submit(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO trades (order_id, side, maker, maker_name, taker, taker_name, amount, rate, fee, at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setLong(1, t.orderId());
                ps.setString(2, t.side().name());
                ps.setString(3, t.maker().toString());
                ps.setString(4, t.makerName());
                ps.setString(5, t.taker().toString());
                ps.setString(6, t.takerName());
                ps.setInt(7, t.amount());
                ps.setLong(8, t.rate());
                ps.setLong(9, t.fee());
                ps.setLong(10, t.at());
                ps.executeUpdate();
            }
        });
    }

    public void insertPayout(Payout p) {
        submit(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO payouts (id, owner, coins, slices, note, created_at) VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setLong(1, p.id());
                ps.setString(2, p.owner().toString());
                ps.setLong(3, p.coins());
                ps.setInt(4, p.slices());
                ps.setString(5, p.note());
                ps.setLong(6, p.at());
                ps.executeUpdate();
            }
        });
    }

    public void deletePayout(long id) {
        submit(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM payouts WHERE id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
        });
    }

    /** Журнал: кто, что сделал, сколько монет/ломтиков ушло (−) или пришло (+). */
    public void log(UUID player, String action, Long orderId, long coins, long slices) {
        long at = System.currentTimeMillis();
        submit(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO log (player, action, order_id, coins, slices, at) VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, player.toString());
                ps.setString(2, action);
                if (orderId == null) {
                    ps.setNull(3, java.sql.Types.INTEGER);
                } else {
                    ps.setLong(3, orderId);
                }
                ps.setLong(4, coins);
                ps.setLong(5, slices);
                ps.setLong(6, at);
                ps.executeUpdate();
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
                log.log(Level.SEVERE, "Ошибка записи в базу биржи", e);
            }
        });
    }

    /** Дописать очередь и закрыть базу (при выключении сервера). */
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                log.warning("База биржи не успела дописать очередь за 10 секунд.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            if (connection != null) {
                connection.close();
            }
        } catch (SQLException ignored) {
        }
    }
}
