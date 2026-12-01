package realsystem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class QueueManager {

    public static Vehicle completeAndPromote(
            Vehicle currentVehicle,
            ChargingPoint chargingPoint
    ) throws SQLException {

        Vehicle nextVehicle = null;

        try (Connection connection = DatabaseConnection.getConnection()) {

            if (connection == null) {
                throw new SQLException("Database connection unavailable.");
            }

            connection.setAutoCommit(false);

            try {

                int portId = chargingPoint.getPortId();

                String portTypeSql = """
                        SELECT charging_type
                        FROM charging_ports
                        WHERE port_id = ?
                        FOR UPDATE
                        """;

                String chargingType;

                try (PreparedStatement statement =
                             connection.prepareStatement(portTypeSql)) {

                    statement.setInt(1, portId);

                    try (ResultSet result = statement.executeQuery()) {

                        if (!result.next()) {
                            throw new SQLException("Charging port not found.");
                        }

                        chargingType = result.getString("charging_type");
                    }
                }

                String completeSql = """
                        UPDATE charging_sessions
                        SET session_status = 'Completed',
                            charging_progress = 100,
                            end_time = CURRENT_TIMESTAMP
                        WHERE vehicle_id = ?
                        AND port_id = ?
                        AND session_status = 'Charging'
                        """;

                try (PreparedStatement statement =
                             connection.prepareStatement(completeSql)) {

                    statement.setString(1, currentVehicle.getVehicleId());
                    statement.setInt(2, portId);

                    statement.executeUpdate();
                }

                StationActivity.record(
                        connection,
                        currentVehicle.getVehicleId(),
                        "COMPLETED",
                        currentVehicle.getVehicleId()
                                + " completed charging at Port "
                                + portId
                );

                String queueSql = """
                        SELECT queue_id, vehicle_id
                        FROM waiting_queue
                        WHERE preferred_charging_type = ?
                        ORDER BY queue_position, queue_id
                        LIMIT 1
                        FOR UPDATE SKIP LOCKED
                        """;

                int queueId = -1;
                String nextVehicleId = null;

                try (PreparedStatement statement =
                             connection.prepareStatement(queueSql)) {

                    statement.setString(1, chargingType);

                    try (ResultSet result = statement.executeQuery()) {

                        if (result.next()) {
                            queueId = result.getInt("queue_id");
                            nextVehicleId = result.getString("vehicle_id");
                        }
                    }
                }

                if (nextVehicleId != null) {

                    String insertSessionSql = """
                            INSERT INTO charging_sessions
                            (vehicle_id, port_id, charging_progress,
                             session_status, start_time)
                            VALUES (?, ?, 0, 'Charging', CURRENT_TIMESTAMP)
                            """;

                    try (PreparedStatement statement =
                                 connection.prepareStatement(insertSessionSql)) {

                        statement.setString(1, nextVehicleId);
                        statement.setInt(2, portId);

                        statement.executeUpdate();
                    }

                    String deleteQueueSql = """
                            DELETE FROM waiting_queue
                            WHERE queue_id = ?
                            """;

                    try (PreparedStatement statement =
                                 connection.prepareStatement(deleteQueueSql)) {

                        statement.setInt(1, queueId);
                        statement.executeUpdate();
                    }

                    String updatePortSql = """
                            UPDATE charging_ports
                            SET port_status = 'Charging'
                            WHERE port_id = ?
                            """;

                    try (PreparedStatement statement =
                                 connection.prepareStatement(updatePortSql)) {

                        statement.setInt(1, portId);
                        statement.executeUpdate();
                    }

                    StationActivity.record(
                            connection,
                            nextVehicleId,
                            "CHARGING_STARTED",
                            nextVehicleId
                                    + " started charging at Port "
                                    + portId
                                    + " from the waiting queue"
                    );

                    nextVehicle = new Vehicle(nextVehicleId);

                } else {

                    String releaseSql = """
                            UPDATE charging_ports
                            SET port_status = 'Available'
                            WHERE port_id = ?
                            """;

                    try (PreparedStatement statement =
                                 connection.prepareStatement(releaseSql)) {

                        statement.setInt(1, portId);
                        statement.executeUpdate();
                    }
                }

                connection.commit();

            } catch (SQLException e) {

                connection.rollback();
                throw e;
            }
        }

        return nextVehicle;
    }


    public static java.util.List<ChargingTask> startWaitingVehiclesOnAvailablePorts()
            throws SQLException {

        java.util.List<ChargingTask> tasks = new java.util.ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection()) {

            if (connection == null) {
                throw new SQLException("Database connection unavailable.");
            }

            connection.setAutoCommit(false);

            try {

                java.util.List<Integer> portIds = new java.util.ArrayList<>();
                java.util.List<String> chargingTypes = new java.util.ArrayList<>();

                String availablePortsSql = """
                    SELECT port_id, charging_type
                    FROM charging_ports
                    WHERE port_status = 'Available'
                    ORDER BY port_id
                    FOR UPDATE SKIP LOCKED
                    """;

                try (PreparedStatement statement =
                             connection.prepareStatement(availablePortsSql);
                     ResultSet result = statement.executeQuery()) {

                    while (result.next()) {
                        portIds.add(result.getInt("port_id"));
                        chargingTypes.add(result.getString("charging_type"));
                    }
                }

                for (int i = 0; i < portIds.size(); i++) {

                    int portId = portIds.get(i);
                    String chargingType = chargingTypes.get(i);

                    String queueSql = """
                        SELECT queue_id, vehicle_id
                        FROM waiting_queue
                        WHERE preferred_charging_type = ?
                        ORDER BY queue_position, queue_id
                        LIMIT 1
                        FOR UPDATE SKIP LOCKED
                        """;

                    int queueId = -1;
                    String vehicleId = null;

                    try (PreparedStatement statement =
                                 connection.prepareStatement(queueSql)) {

                        statement.setString(1, chargingType);

                        try (ResultSet result = statement.executeQuery()) {

                            if (result.next()) {
                                queueId = result.getInt("queue_id");
                                vehicleId = result.getString("vehicle_id");
                            }
                        }
                    }

                    if (vehicleId == null) {
                        continue;
                    }

                    String insertSessionSql = """
                        INSERT INTO charging_sessions
                        (vehicle_id, port_id, charging_progress,
                         session_status, start_time)
                        VALUES (?, ?, 0, 'Charging', CURRENT_TIMESTAMP)
                        """;

                    try (PreparedStatement statement =
                                 connection.prepareStatement(insertSessionSql)) {

                        statement.setString(1, vehicleId);
                        statement.setInt(2, portId);
                        statement.executeUpdate();
                    }

                    String deleteQueueSql = """
                        DELETE FROM waiting_queue
                        WHERE queue_id = ?
                        """;

                    try (PreparedStatement statement =
                                 connection.prepareStatement(deleteQueueSql)) {

                        statement.setInt(1, queueId);
                        statement.executeUpdate();
                    }

                    String updatePortSql = """
                        UPDATE charging_ports
                        SET port_status = 'Charging'
                        WHERE port_id = ?
                        """;

                    try (PreparedStatement statement =
                                 connection.prepareStatement(updatePortSql)) {

                        statement.setInt(1, portId);
                        statement.executeUpdate();
                    }

                    StationActivity.record(
                            connection,
                            vehicleId,
                            "CHARGING_STARTED",
                            vehicleId + " started charging at Port "
                                    + portId + " from the waiting queue"
                    );

                    tasks.add(
                            new ChargingTask(
                                    new Vehicle(vehicleId),
                                    new ChargingPoint(portId),
                                    0
                            )
                    );
                }

                connection.commit();

            } catch (SQLException e) {

                connection.rollback();
                throw e;
            }
        }

        return tasks;
    }

}
