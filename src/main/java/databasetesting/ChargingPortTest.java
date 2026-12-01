package databasetesting;

import realsystem.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ChargingPortTest {

    public static void main(String[] args) {

        String sql = "SELECT port_id, port_status, charging_type FROM charging_ports";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            System.out.println("\n===== EV CHARGING PORT RECORDS =====");

            while (result.next()) {
                System.out.println("Port ID: " + result.getInt("port_id"));
                System.out.println("Port Status: " + result.getString("port_status"));
                System.out.println("Charging Type: " + result.getString("charging_type"));
                System.out.println("-----------------------------");
            }

        } catch (SQLException e) {
            System.out.println("Unable to retrieve charging port records.");
            e.printStackTrace();
        }
    }
}
