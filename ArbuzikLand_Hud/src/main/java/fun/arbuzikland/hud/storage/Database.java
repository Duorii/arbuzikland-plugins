package fun.arbuzikland.hud.storage;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Одна база SQLite на весь плагин (plugins/ArbuzikLand_Hud/data.db) и один поток для неё.
 * Все запросы идут через {@link #run}, поэтому главный поток никогда не ждёт диск,
 * а операции выполняются строго по очереди (без гонок и блокировок).
 */
public final class Database {

    @FunctionalInterface
    public interface SqlTask<T> {
        T call(Connection c) throws SQLException;
    }

    private final File file;
    private final Logger log;
    private final ExecutorService executor;
    private Connection connection;

    public Database(File file, Logger log) {
        this.file = file;
        this.log = log;
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "ArbuzikHud-DB");
            t.setDaemon(true);
            return t;
        });
    }

    /** Открыть базу. Вызывается один раз при старте, синхронно (до регистрации событий). */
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
        }
    }

    /** Синхронный доступ — только для создания таблиц при старте. */
    public Connection connection() {
        return connection;
    }

    public <T> CompletableFuture<T> run(SqlTask<T> task) {
        CompletableFuture<T> f = new CompletableFuture<>();
        executor.execute(() -> {
            try {
                f.complete(task.call(connection));
            } catch (Throwable e) {
                log.log(Level.SEVERE, "Ошибка базы данных", e);
                f.completeExceptionally(e);
            }
        });
        return f;
    }

    /** То же, но в транзакции: при исключении всё откатывается. */
    public <T> CompletableFuture<T> tx(SqlTask<T> task) {
        return run(c -> {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                T result = task.call(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(auto);
            }
        });
    }

    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                log.warning("База не успела дописать операции за 5 секунд.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                log.warning("Ошибка при закрытии базы: " + e.getMessage());
            }
        }
    }
}
