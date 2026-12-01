package databasetesting;

import realsystem.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class WaitingQueueTest {

    public static void main(String[] args) {

        String sql = "SELECT queue_id, vehicle_id, queue_position FROM waiting_queue ORDER BY queue_position";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            System.out.println("\n===== EV WAITING QUEUE RECORDS =====");

            while (result.next()) {
                System.out.println("Queue ID: " + result.getInt("queue_id"));
                System.out.println("realsystem.Vehicle ID: " + result.getString("vehicle_id"));
                System.out.println("Queue Position: " + result.getInt("queue_position"));
                System.out.println("-----------------------------");
            }

        } catch (SQLException e) {
            System.out.println("Unable to retrieve waiting queue records.");
            e.printStackTrace();
        }
    }
}
