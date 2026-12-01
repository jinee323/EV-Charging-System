package databasetesting;

import realsystem.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ChargingSessionTest {

    public static void main(String[] args) {

        String sql = "SELECT session_id, vehicle_id, port_id, charging_progress, session_status FROM charging_sessions ORDER BY session_id ASC";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            System.out.println("\n===== EV CHARGING SESSION RECORDS =====");

            while (result.next()) {
                System.out.println("Session ID: " + result.getInt("session_id"));
                System.out.println("realsystem.Vehicle ID: " + result.getString("vehicle_id"));
                System.out.println("Port ID: " + result.getInt("port_id"));
                System.out.println("Charging Progress: " + result.getInt("charging_progress") + "%");
                System.out.println("Session Status: " + result.getString("session_status"));
                System.out.println("-----------------------------");
            }

        } catch (SQLException e) {
            System.out.println("Unable to retrieve charging session records.");
            e.printStackTrace();
        }
    }
}
