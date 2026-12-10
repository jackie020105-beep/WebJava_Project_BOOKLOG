package booklog.admin;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import booklog.book.service.BookCoverStorage;
import booklog.util.DbConnection;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

@WebListener
public final class AdminCoverCleanup implements ServletContextListener {
    private static final Duration RECOVERY_DELAY = Duration.ofHours(1);
    private static final String REFERENCED = """
            EXISTS (SELECT 1 FROM T_BOOK B WHERE B.COVER_FILE_ID = F.FILE_ID)
            OR EXISTS (SELECT 1 FROM T_BOOK_REQUEST R WHERE R.COVER_FILE_ID = F.FILE_ID)
            """;
    private ScheduledExecutorService executor;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext context = event.getServletContext();
        executor = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "booklog-cover-cleanup");
            thread.setDaemon(true);
            return thread;
        });
        executor.scheduleWithFixedDelay(() -> run(context, () -> processQueue(context)), 2, 15, TimeUnit.SECONDS);
        executor.scheduleWithFixedDelay(() -> run(context, AdminCoverCleanup::recoverOrphans), 5, 15, TimeUnit.MINUTES);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    public static void queueCover(Connection connection, long fileId) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT STORAGE_KEY FROM T_LOCAL_FILE WHERE FILE_ID = ?")) {
            statement.setLong(1, fileId);
            try (var rows = statement.executeQuery()) {
                if (rows.next()) {
                    queueKey(connection, rows.getString(1));
                }
            }
        }
    }

    static void queueAfterFailure(String key) throws SQLException {
        // A failed commit may have reached Oracle. The worker checks references before deleting.
        try (var conn = DbConnection.open()) {
            queueKey(conn, key);
        }
    }

    private static void queueKey(Connection connection, String key) throws SQLException {
        try (var statement = connection.prepareStatement("INSERT INTO T_FILE_CLEANUP (STORAGE_KEY) VALUES (?)")) {
            statement.setString(1, key);
            statement.executeUpdate();
        } catch (SQLException error) {
            if (error.getErrorCode() != 1) {
                throw error;
            }
        }
    }

    private static void processQueue(ServletContext context) throws SQLException {
        try (var conn = DbConnection.open()) {
            List<String> keys = new ArrayList<>();
            try (var statement = conn.prepareStatement("""
                    SELECT Q.STORAGE_KEY FROM T_FILE_CLEANUP Q
                    WHERE NOT EXISTS (
                        SELECT 1 FROM T_LOCAL_FILE F WHERE F.STORAGE_KEY = Q.STORAGE_KEY AND (%s)
                    )
                    ORDER BY COALESCE(Q.LAST_ATTEMPT_AT, Q.QUEUED_AT), Q.STORAGE_KEY
                    FETCH FIRST 25 ROWS ONLY
                    """.formatted(REFERENCED)); var rows = statement.executeQuery()) {
                while (rows.next()) {
                    keys.add(rows.getString(1));
                }
            }
            conn.setAutoCommit(false);
            for (String key : keys) {
                try {
                    cleanOne(conn, key, context);
                    conn.commit();
                } catch (SQLException error) {
                    conn.rollback();
                    context.log("BOOKLOG cover cleanup SQL error: " + error.getErrorCode());
                }
            }
        }
    }

    private static void cleanOne(Connection conn, String key, ServletContext context) throws SQLException {
        try (var claim = conn.prepareStatement(
                "SELECT STORAGE_KEY FROM T_FILE_CLEANUP WHERE STORAGE_KEY = ? FOR UPDATE SKIP LOCKED")) {
            claim.setString(1, key);
            try (var rows = claim.executeQuery()) {
                if (!rows.next()) {
                    return;
                }
            }
        }

        // Keep the Oracle foreign keys in charge of the file reference until any old metadata is removed.
        try (var delete = conn.prepareStatement("""
                DELETE FROM T_LOCAL_FILE F WHERE F.STORAGE_KEY = ? AND NOT (%s)
                """.formatted(REFERENCED))) {
            delete.setString(1, key);
            delete.executeUpdate();
        }

        if (registered(conn, key)) {
            return;
        }
        try {
            BookCoverStorage.deleteIfExists(key);
        } catch (IOException error) {
            try (var retry = conn.prepareStatement("""
                    UPDATE T_FILE_CLEANUP SET LAST_ATTEMPT_AT = SYSTIMESTAMP,
                        ATTEMPT_COUNT = LEAST(ATTEMPT_COUNT + 1, 999999999) WHERE STORAGE_KEY = ?
                    """)) {
                retry.setString(1, key);
                retry.executeUpdate();
            }
            context.log("BOOKLOG cover cleanup will retry after a storage error");
            return;
        }

        try (var finish = conn.prepareStatement("DELETE FROM T_FILE_CLEANUP WHERE STORAGE_KEY = ?")) {
            finish.setString(1, key);
            finish.executeUpdate();
        }
    }

    private static boolean registered(Connection conn, String key) throws SQLException {
        try (var statement = conn.prepareStatement("SELECT 1 FROM T_LOCAL_FILE WHERE STORAGE_KEY = ?")) {
            statement.setString(1, key);
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    private static void recoverOrphans() throws IOException, SQLException {
        var cutoff = Instant.now().minus(RECOVERY_DELAY);
        try (var conn = DbConnection.open()) {
            try (var statement = conn.prepareStatement("""
                    MERGE INTO T_FILE_CLEANUP Q
                    USING (SELECT F.STORAGE_KEY FROM T_LOCAL_FILE F
                           WHERE F.CREATED_AT < ? AND NOT (%s)) O
                    ON (Q.STORAGE_KEY = O.STORAGE_KEY)
                    WHEN NOT MATCHED THEN INSERT (STORAGE_KEY) VALUES (O.STORAGE_KEY)
                    """.formatted(REFERENCED))) {
                statement.setObject(1, cutoff.atOffset(java.time.ZoneOffset.UTC));
                statement.executeUpdate();
            }
            // Allow in-flight uploads to commit before an untracked file becomes a recovery candidate.
            for (String key : BookCoverStorage.olderStoredKeys(cutoff)) {
                if (!registered(conn, key)) {
                    queueKey(conn, key);
                }
            }
        }
    }

    private static void run(ServletContext context, CleanupAction action) {
        try {
            action.run();
        } catch (IOException | SQLException | RuntimeException error) {
            context.log("BOOKLOG cover cleanup will retry: " + error.getClass().getSimpleName());
        }
    }

    @FunctionalInterface
    private interface CleanupAction {
        void run() throws IOException, SQLException;
    }
}
