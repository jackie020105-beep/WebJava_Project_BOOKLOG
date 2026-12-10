package booklog.admin;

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
            try (var connection = DbConnection.open(); var statement = connection.prepareStatement("""
                    DELETE FROM T_MOD_ACTION WHERE RETAIN_UNTIL <= SYSTIMESTAMP
                    """)) {
                statement.executeUpdate();
            } catch (SQLException error) {
                event.getServletContext().log("BOOKLOG member action retention SQL error: " + error.getErrorCode());
            }
        }, 0, 1, TimeUnit.HOURS);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }
}
