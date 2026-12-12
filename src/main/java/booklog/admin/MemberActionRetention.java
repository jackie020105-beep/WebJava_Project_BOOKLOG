package booklog.admin;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import booklog.util.DbConnection;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

@WebListener
public final class MemberActionRetention implements ServletContextListener {
    private ScheduledExecutorService scheduler;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "booklog-member-action-retention");
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleWithFixedDelay(() -> {
            try (var connection = DbConnection.open()) {
                connection.setAutoCommit(false);
                try {
                    purgeExpired(connection);
                    connection.commit();
                } catch (SQLException error) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackError) {
                        error.addSuppressed(rollbackError);
                    }
                    throw error;
                }
            } catch (SQLException error) {
                event.getServletContext().log("BOOKLOG member action retention SQL error: " + error.getErrorCode());
            }
        }, 0, 1, TimeUnit.HOURS);
    }

    static void purgeExpired(Connection connection) throws SQLException {
        try (var statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM T_REPORT_PARTY WHERE RETAIN_UNTIL <= SYSTIMESTAMP");
            statement.executeUpdate("DELETE FROM T_MOD_ACTION WHERE RETAIN_UNTIL <= SYSTIMESTAMP");
            statement.executeUpdate("""
                    DELETE FROM T_REPORT R
                    WHERE NOT EXISTS (SELECT 1 FROM T_REPORT_PARTY P WHERE P.REPORT_ID = R.REPORT_ID)
                      AND NOT EXISTS (SELECT 1 FROM T_MOD_ACTION A WHERE A.REPORT_ID = R.REPORT_ID)
                    """);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }
}
