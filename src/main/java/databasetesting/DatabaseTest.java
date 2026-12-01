package databasetesting;

import realsystem.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class DatabaseTest {

    public static void main(String[] args) {

        String sql = "SELECT vehicle_id, vehicle_type FROM vehicles";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            System.out.println("\n===== EV VEHICLE RECORDS =====");

            while (result.next()) {
                System.out.println("Vehicle ID: " + result.getString("vehicle_id"));
                System.out.println("Vehicle Type: " + result.getString("vehicle_type"));
                System.out.println("-----------------------------");
            }

        } catch (SQLException e) {
            System.out.println("Unable to retrieve vehicle records.");
            e.printStackTrace();
        }
    }
}
