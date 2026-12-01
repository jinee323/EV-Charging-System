package realsystem;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    private static final String URL = System.getenv("DB_URL");
    private static final String USER = System.getenv("DB_USER");
    private static final String PASSWORD = System.getenv("DB_PASSWORD");

    public static Connection getConnection() {

        try {
            Connection connection = DriverManager.getConnection(
                    URL, USER, PASSWORD
            );

            System.out.println("Supabase database connected successfully!");

            return connection;

        } catch (SQLException e) {
            throw new RuntimeException("Database connection failed!", e);
        }
    }

    public static void main(String[] args) {
        getConnection();
    }
}
