package realsystem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class StationActivity {

    public static void record(
            Connection connection,
            String vehicleId,
            String activityType,
            String description
    ) throws SQLException {

        String sql = """
                INSERT INTO station_activities
                (vehicle_id, activity_type, description)
                VALUES (?, ?, ?)
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, vehicleId);
            statement.setString(2, activityType);
            statement.setString(3, description);

            statement.executeUpdate();
        }
    }
}
