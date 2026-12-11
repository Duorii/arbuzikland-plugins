package fun.arbuzikland.auction.storage;

import fun.arbuzikland.auction.model.Lot;
import fun.arbuzikland.auction.model.StoredItem;
import org.bukkit.inventory.ItemStack;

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
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * База аукциона (plugins/ArbuzikLand_Auction/auction.db, SQLite).
 *
 * Правда живёт в памяти ({@code AuctionService}), а сюда изменения пишутся по очереди
 * в отдельном потоке — главный поток никогда не ждёт диск. При старте всё читается один раз.
 */
public final class AuctionStorage {

    @FunctionalInterface
    public interface SqlTask {
        void run(Connection c) throws SQLException;
    }

    public record Loaded(List<Lot> lots, List<StoredItem> stored, long maxLotId, long maxStoredId) {}

    private final File file;
    private final Logger log;
    private final ExecutorService executor;
    private Connection connection;

    public AuctionStorage(File file, Logger log) {
        this.file = file;
        this.log = log;
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "ArbuzikAuction-DB");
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
                    CREATE TABLE IF NOT EXISTS lots (
                        id INTEGER PRIMARY KEY,
                        seller TEXT NOT NULL,
                        seller_name TEXT NOT NULL,
                        item BLOB NOT NULL,
                        amount INTEGER NOT NULL,
                        unit_price INTEGER NOT NULL,
                        created_at INTEGER NOT NULL,
                        expires_at INTEGER NOT NULL,
                        total_price INTEGER,
                        whole INTEGER NOT NULL DEFAULT 0
                    )""");
            migrateLots(st);
            st.execute("""
                    CREATE TABLE IF NOT EXISTS storage (
                        id INTEGER PRIMARY KEY,
                        owner TEXT NOT NULL,
                        item BLOB NOT NULL,
                        amount INTEGER NOT NULL,
                        reason TEXT NOT NULL,
                        stored_at INTEGER NOT NULL
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS notices (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        owner TEXT NOT NULL,
                        text TEXT NOT NULL,
                        created_at INTEGER NOT NULL
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS sales (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        lot_id INTEGER NOT NULL,
                        seller TEXT NOT NULL,
                        buyer TEXT NOT NULL,
                        buyer_name TEXT NOT NULL,
                        material TEXT NOT NULL,
                        amount INTEGER NOT NULL,
                        total INTEGER NOT NULL,
                        tax INTEGER NOT NULL,
                        at INTEGER NOT NULL
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS notices_owner ON notices(owner)");
        }
    }

    /** Старые базы (цена за штуку): добавить цену остатка и флаг «целиком». */
    private void migrateLots(Statement st) throws SQLException {
        java.util.Set<String> cols = new java.util.HashSet<>();
        try (ResultSet rs = st.executeQuery("PRAGMA table_info(lots)")) {
            while (rs.next()) {
                cols.add(rs.getString("name"));
            }
        }
        if (!cols.contains("total_price")) {
            st.execute("ALTER TABLE lots ADD COLUMN total_price INTEGER");
        }
        if (!cols.contains("whole")) {
            st.execute("ALTER TABLE lots ADD COLUMN whole INTEGER NOT NULL DEFAULT 0");
        }
        st.execute("UPDATE lots SET total_price = unit_price * amount WHERE total_price IS NULL");
    }

    /** Прочитать всё при старте (синхронно, до регистрации событий). */
    public Loaded loadAll() throws SQLException {
        List<Lot> lots = new ArrayList<>();
        List<StoredItem> stored = new ArrayList<>();
        long maxLot = 0;
        long maxStored = 0;
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, seller, seller_name, item, amount, total_price, whole, created_at, expires_at FROM lots")) {
            while (rs.next()) {
                long id = rs.getLong(1);
                maxLot = Math.max(maxLot, id);
                ItemStack item = decode(rs.getBytes(4), "лот " + id);
                if (item == null) {
                    continue;
                }
                lots.add(new Lot(id, UUID.fromString(rs.getString(2)), rs.getString(3), item,
                        rs.getInt(5), rs.getLong(6), rs.getInt(7) != 0, rs.getLong(8), rs.getLong(9)));
            }
        }
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, owner, item, amount, reason, stored_at FROM storage")) {
            while (rs.next()) {
                long id = rs.getLong(1);
                maxStored = Math.max(maxStored, id);
                ItemStack item = decode(rs.getBytes(3), "склад " + id);
                if (item == null) {
                    continue;
                }
                StoredItem.Reason reason;
                try {
                    reason = StoredItem.Reason.valueOf(rs.getString(5));
                } catch (IllegalArgumentException e) {
                    reason = StoredItem.Reason.EXPIRED;
                }
                stored.add(new StoredItem(id, UUID.fromString(rs.getString(2)), item, rs.getInt(4), reason, rs.getLong(6)));
            }
        }
        return new Loaded(lots, stored, maxLot, maxStored);
    }

    private ItemStack decode(byte[] bytes, String what) {
        try {
            return ItemStack.deserializeBytes(bytes);
        } catch (RuntimeException e) {
            log.log(Level.WARNING, "Не прочитать предмет (" + what + "), пропускаю", e);
            return null;
        }
    }

    // ---------- запись (в потоке базы) ----------

    public void insertLot(Lot lot) {
        byte[] item = lot.sample().serializeAsBytes();
        long id = lot.id();
        String seller = lot.seller().toString();
        String name = lot.sellerName();
        int amount = lot.amount();
        long price = lot.totalPrice();
        long unit = Math.max(1, Math.round(lot.unitPrice()));
        int whole = lot.whole() ? 1 : 0;
        long created = lot.createdAt();
        long expires = lot.expiresAt();
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT OR REPLACE INTO lots (id, seller, seller_name, item, amount, unit_price, created_at, expires_at, total_price, whole) VALUES (?,?,?,?,?,?,?,?,?,?)")) {
                ps.setLong(1, id);
                ps.setString(2, seller);
                ps.setString(3, name);
                ps.setBytes(4, item);
                ps.setInt(5, amount);
                ps.setLong(6, unit);
                ps.setLong(7, created);
                ps.setLong(8, expires);
                ps.setLong(9, price);
                ps.setInt(10, whole);
                ps.executeUpdate();
            }
        });
    }

    public void updateLotAmount(long id, int amount, long totalPrice) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE lots SET amount = ?, total_price = ? WHERE id = ?")) {
                ps.setInt(1, amount);
                ps.setLong(2, totalPrice);
                ps.setLong(3, id);
                ps.executeUpdate();
            }
        });
    }

    public void deleteLot(long id) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM lots WHERE id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
        });
    }

    public void insertStored(StoredItem s) {
        byte[] item = s.sample().serializeAsBytes();
        long id = s.id();
        String owner = s.owner().toString();
        int amount = s.amount();
        String reason = s.reason().name();
        long at = s.storedAt();
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT OR REPLACE INTO storage (id, owner, item, amount, reason, stored_at) VALUES (?,?,?,?,?,?)")) {
                ps.setLong(1, id);
                ps.setString(2, owner);
                ps.setBytes(3, item);
                ps.setInt(4, amount);
                ps.setString(5, reason);
                ps.setLong(6, at);
                ps.executeUpdate();
            }
        });
    }

    public void updateStoredAmount(long id, int amount) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE storage SET amount = ? WHERE id = ?")) {
                ps.setInt(1, amount);
                ps.setLong(2, id);
                ps.executeUpdate();
            }
        });
    }

    public void deleteStored(long id) {
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM storage WHERE id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
        });
    }

    public void logSale(long lotId, UUID seller, UUID buyer, String buyerName, String material, int amount, long total, long tax) {
        long at = System.currentTimeMillis();
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO sales (lot_id, seller, buyer, buyer_name, material, amount, total, tax, at) VALUES (?,?,?,?,?,?,?,?,?)")) {
                ps.setLong(1, lotId);
                ps.setString(2, seller.toString());
                ps.setString(3, buyer.toString());
                ps.setString(4, buyerName);
                ps.setString(5, material);
                ps.setInt(6, amount);
                ps.setLong(7, total);
                ps.setLong(8, tax);
                ps.setLong(9, at);
                ps.executeUpdate();
            }
        });
    }

    public void addNotice(UUID owner, String miniMessage) {
        long at = System.currentTimeMillis();
        write(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO notices (owner, text, created_at) VALUES (?,?,?)")) {
                ps.setString(1, owner.toString());
                ps.setString(2, miniMessage);
                ps.setLong(3, at);
                ps.executeUpdate();
            }
        });
    }

    /** Забрать и удалить накопленные уведомления игрока; callback вызывается в потоке базы. */
    public void popNotices(UUID owner, Consumer<List<String>> callback) {
        write(c -> {
            List<String> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT text FROM notices WHERE owner = ? ORDER BY id")) {
                ps.setString(1, owner.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(rs.getString(1));
                    }
                }
            }
            if (!out.isEmpty()) {
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM notices WHERE owner = ?")) {
                    ps.setString(1, owner.toString());
                    ps.executeUpdate();
                }
            }
            callback.accept(out);
        });
    }

    /** Вайп: стереть лоты, склад и уведомления (историю продаж оставляем). */
    public CompletableFuture<Void> wipe() {
        CompletableFuture<Void> f = new CompletableFuture<>();
        executor.execute(() -> {
            try (Statement st = connection.createStatement()) {
                st.execute("DELETE FROM lots");
                st.execute("DELETE FROM storage");
                st.execute("DELETE FROM notices");
                f.complete(null);
            } catch (SQLException e) {
                log.log(Level.SEVERE, "Ошибка вайпа аукциона", e);
                f.completeExceptionally(e);
            }
        });
        return f;
    }

    private void write(SqlTask task) {
        executor.execute(() -> {
            try {
                task.run(connection);
            } catch (Throwable e) {
                log.log(Level.SEVERE, "Ошибка базы аукциона", e);
            }
        });
    }

    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                log.warning("База аукциона не успела дописать изменения за 10 секунд");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            if (connection != null) {
                connection.close();
            }
        } catch (SQLException ignored) {
            // при выключении сервера уже неважно
        }
    }
}
