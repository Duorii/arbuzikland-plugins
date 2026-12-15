package fun.arbuzikland.core;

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
 * plugins/ArbuzikLand_Core/core.db (SQLite) и один поток для неё: главный поток диск не ждёт,
 * запросы выполняются строго по очереди.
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
            Thread t = new Thread(r, "ArbuzikCore-DB");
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
                    CREATE TABLE IF NOT EXISTS stats (
                        uuid   TEXT NOT NULL,
                        season TEXT NOT NULL,
                        key    TEXT NOT NULL,
                        value  INTEGER NOT NULL,
                        PRIMARY KEY (uuid, season, key)
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS stats_top ON stats (key, season, value)");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS names (
                        uuid TEXT PRIMARY KEY,
                        name TEXT NOT NULL
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS economy_log (
                        id       INTEGER PRIMARY KEY AUTOINCREMENT,
                        ts       INTEGER NOT NULL,
                        uuid     TEXT NOT NULL,
                        currency TEXT NOT NULL,
                        delta    INTEGER NOT NULL,
                        balance  INTEGER NOT NULL,
                        reason   TEXT NOT NULL
                    )""");
            st.execute("CREATE INDEX IF NOT EXISTS economy_log_uuid ON economy_log (uuid, ts)");
        }
    }

    public <T> CompletableFuture<T> run(SqlTask<T> task) {
        CompletableFuture<T> f = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                try {
                    f.complete(task.call(connection));
                } catch (Throwable e) {
                    log.log(Level.SEVERE, "Ошибка базы ядра", e);
                    f.completeExceptionally(e);
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            f.completeExceptionally(e);
        }
        return f;
    }

    /** Дописать очередь и закрыть базу (выключение сервера). */
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                log.warning("База ядра не успела записать всё за 10 с.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            if (connection != null) connection.close();
        } catch (SQLException ignored) {
        }
    }
}
