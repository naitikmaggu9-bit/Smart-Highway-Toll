package tollplaza.jdbc;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class DBConnection {

    public static final String DEFAULT_CONFIG_PATH = "config" + File.separator + "db.properties";
    public static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/tollplaza_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";

    private static String url = DEFAULT_URL;
    private static String username = "";
    private static String password = "";
    private static String configSource = "Unconfigured (awaiting properties/env/user input)";

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException ignored) {
        }
    }

    public static synchronized void loadConfig(String propertiesPath) {
        Properties props = new Properties();
        String source = "Unconfigured (awaiting properties/env/user input)";
        if (propertiesPath != null && !propertiesPath.trim().isEmpty()) {
            File propFile = new File(propertiesPath);
            if (propFile.exists() && propFile.isFile()) {
                try (FileInputStream fis = new FileInputStream(propFile)) {
                    props.load(fis);
                    source = "Properties file: " + propFile.getPath();
                } catch (IOException e) {
                    source = "Failed reading " + propFile.getPath() + ": " + e.getMessage();
                }
            }
        }
        String envUrl = System.getenv("TOLLPLAZA_DB_URL");
        String envUser = System.getenv("TOLLPLAZA_DB_USER");
        String envPass = System.getenv("TOLLPLAZA_DB_PASS");
        url = firstNonBlank(envUrl, props.getProperty("db.url"), DEFAULT_URL);
        username = firstNonBlank(envUser, props.getProperty("db.username"), "");
        password = firstNonBlank(envPass, props.getProperty("db.password"), "");
        configSource = (envUrl != null || envUser != null || envPass != null)
                ? "Environment Variables (TOLLPLAZA_DB_*)" : source;
    }

    public static synchronized void setCredentials(String dbUrl, String user, String pass) {
        if (dbUrl != null && !dbUrl.trim().isEmpty()) {
            url = dbUrl.trim();
        }
        username = (user != null) ? user.trim() : "";
        password = (pass != null) ? pass : "";
        configSource = "Runtime Input / Applied Config";
    }

    public static boolean isDriverAvailable() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public static synchronized DbHealthStatus checkHealth() {
        if (!isDriverAvailable()) {
            return new DbHealthStatus(false, false,
                    "MySQL JDBC Driver not found in classpath. Add mysql-connector-j-*.jar to lib/.");
        }
        if (username == null || username.trim().isEmpty()) {
            return new DbHealthStatus(true, false,
                    "DB credentials unconfigured. Set config/db.properties, TOLLPLAZA_DB_* env vars, or enter in menu.");
        }
        try (Connection conn = getConnection()) {
            boolean ok = conn != null && !conn.isClosed();
            return new DbHealthStatus(true, ok, ok ? "Connected to MySQL (" + url + ")" : "Connection returned closed.");
        } catch (SQLException e) {
            return new DbHealthStatus(true, false, "MySQL unavailable (" + e.getMessage() + "). Falling back to local file mode.");
        }
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            return false;
        }
    }

    public static synchronized String getUrl() {
        return url;
    }

    public static synchronized String getUsername() {
        return username;
    }

    public static synchronized String getConfigSource() {
        return configSource;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) return v.trim();
        }
        return "";
    }

    public record DbHealthStatus(boolean driverPresent, boolean connected, String message) {}

    /** Unchecked exception wrapping low-level JDBC/IO failures while preserving root cause. */
    public static class TollDataAccessException extends RuntimeException {
        private final String operation;

        public TollDataAccessException(String operation, String message) {
            super(String.format("[%s] %s", operation, message));
            this.operation = operation;
        }

        public TollDataAccessException(String operation, String message, Throwable cause) {
            super(String.format("[%s] %s", operation, message), cause);
            this.operation = operation;
        }

        public String getOperation() {
            return operation;
        }
    }
}
