package booklog.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DbConnection {
    private static final String URL = "jdbc:oracle:thin:@//localhost:1521/FREEPDB1";
    private static final String USER = "BOOKLOG";

    private DbConnection() {
    }

    public static Connection open() throws SQLException {
        String password = System.getenv("BOOKLOG_DB_PASSWORD");
        if (password == null || password.isEmpty()) {
            throw new SQLException("Set BOOKLOG_DB_PASSWORD in the Tomcat launch configuration.");
        }

        try {
            Class.forName("oracle.jdbc.OracleDriver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("Oracle JDBC driver could not be loaded.", e);
        }

        return DriverManager.getConnection(URL, USER, password);
    }
}