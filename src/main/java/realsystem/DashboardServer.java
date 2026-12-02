package realsystem;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DashboardServer {

    private static final ObjectMapper mapper = new ObjectMapper();
    private static final ExecutorService chargingExecutor =
            Executors.newFixedThreadPool(5);

    public static void main(String[] args) {

        try {
            int port = Integer.parseInt(
                    System.getenv().getOrDefault("PORT", "8080")
            );

            HttpServer server = HttpServer.create(
                    new InetSocketAddress(port), 0
            );

            ExecutorService requestExecutor =
                    Executors.newFixedThreadPool(10);

            server.setExecutor(requestExecutor);

            server.createContext("/api/dashboard", exchange -> {

                setCorsHeaders(exchange);

                if (exchange.getRequestMethod().equals("OPTIONS")) {
                    exchange.sendResponseHeaders(204, -1);
                    exchange.close();
                    return;
                }

                if (!exchange.getRequestMethod().equals("GET")) {
                    sendJson(exchange, 405, Map.of(
                            "error", "Method not allowed"
                    ));
                    return;
                }

                try {
                    Map<String, Object> dashboardData = getDashboardData();
                    sendJson(exchange, 200, dashboardData);

                } catch (Exception e) {
                    e.printStackTrace();

                    sendJson(exchange, 500, Map.of(
                            "error", "Unable to retrieve dashboard data"
                    ));
                }
            });

            server.createContext("/api/requests", exchange -> {

                setCorsHeaders(exchange);

                if (exchange.getRequestMethod().equals("OPTIONS")) {
                    exchange.sendResponseHeaders(204, -1);
                    exchange.close();
                    return;
                }

                if (!exchange.getRequestMethod().equals("POST")) {
                    sendJson(exchange, 405, Map.of(
                            "error", "Method not allowed"
                    ));
                    return;
                }

                try {
                    System.out.println(
                            "Request received by: "
                                    + Thread.currentThread().getName()
                    );

                    handleChargingRequest(exchange);

                } catch (IllegalArgumentException e) {

                    sendJson(exchange, 400, Map.of(
                            "error", e.getMessage()
                    ));

                } catch (Exception e) {

                    e.printStackTrace();

                    sendJson(exchange, 500, Map.of(
                            "error", "Unable to process charging request"
                    ));
                }
            });

            recoverChargingSessions();

            java.util.List<ChargingTask> queuedTasks =
                    QueueManager.startWaitingVehiclesOnAvailablePorts();

            for (ChargingTask task : queuedTasks) {
                chargingExecutor.submit(task);
            }

            server.start();

            System.out.println("==================================");
            System.out.println("EV Charging Dashboard API Started");
            System.out.println("Dashboard: http://localhost:8080/api/dashboard");
            System.out.println("Requests:  http://localhost:8080/api/requests");
            System.out.println("==================================");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    private static void setCorsHeaders(HttpExchange exchange) {

        exchange.getResponseHeaders().set(
                "Access-Control-Allow-Origin", "*"
        );

        exchange.getResponseHeaders().set(
                "Content-Type", "application/json; charset=UTF-8"
        );

        exchange.getResponseHeaders().set(
                "Access-Control-Allow-Methods", "GET, POST, OPTIONS"
        );

        exchange.getResponseHeaders().set(
                "Access-Control-Allow-Headers", "Content-Type"
        );
    }


    private static void sendJson(
            HttpExchange exchange,
            int statusCode,
            Object responseData
    ) throws IOException {

        byte[] response = mapper.writeValueAsBytes(responseData);

        exchange.sendResponseHeaders(statusCode, response.length);

        try (OutputStream output = exchange.getResponseBody()) {
            output.write(response);
        }
    }


    private static void handleChargingRequest(HttpExchange exchange)
            throws Exception {

        JsonNode request = mapper.readTree(exchange.getRequestBody());

        String vehicleId = request.hasNonNull("vehicleId")
                ? request.get("vehicleId").asText().trim()
                : "";

        String chargingType = request.hasNonNull("chargingType")
                ? request.get("chargingType").asText().trim()
                : "";

        if (vehicleId.isEmpty()) {
            throw new IllegalArgumentException("realsystem.Vehicle ID is required.");
        }

        if (!chargingType.equals("Standard")
                && !chargingType.equals("Fast")) {

            throw new IllegalArgumentException(
                    "Please select Standard or Fast charging."
            );
        }

        try (Connection connection = DatabaseConnection.getConnection()) {

            if (connection == null) {
                throw new SQLException("Database connection unavailable.");
            }

            connection.setAutoCommit(false);

            try {

                String duplicateSql = """
                        SELECT
                            EXISTS (
                                SELECT 1 FROM charging_sessions
                                WHERE vehicle_id = ?
                                AND session_status = 'Charging'
                            )
                            OR EXISTS (
                                SELECT 1 FROM waiting_queue
                                WHERE vehicle_id = ?
                            ) AS already_requested
                        """;

                try (PreparedStatement statement =
                             connection.prepareStatement(duplicateSql)) {

                    statement.setString(1, vehicleId);
                    statement.setString(2, vehicleId);

                    try (ResultSet result = statement.executeQuery()) {

                        if (result.next()
                                && result.getBoolean("already_requested")) {

                            connection.rollback();

                            sendJson(exchange, 409, Map.of(
                                    "error",
                                    "This vehicle is already charging or waiting."
                            ));

                            return;
                        }
                    }
                }


                String insertVehicleSql = """
                        INSERT INTO vehicles (vehicle_id, vehicle_type)
                        VALUES (?, 'Electric realsystem.Vehicle')
                        ON CONFLICT (vehicle_id) DO NOTHING
                        """;

                try (PreparedStatement statement =
                             connection.prepareStatement(insertVehicleSql)) {

                    statement.setString(1, vehicleId);
                    statement.executeUpdate();
                }


                String availablePortSql = """
                        SELECT port_id
                        FROM charging_ports
                        WHERE port_status = 'Available'
                        AND charging_type = ?
                        ORDER BY port_id
                        LIMIT 1
                        FOR UPDATE SKIP LOCKED
                        """;

                Integer portId = null;

                try (PreparedStatement statement =
                             connection.prepareStatement(availablePortSql)) {

                    statement.setString(1, chargingType);

                    try (ResultSet result = statement.executeQuery()) {

                        if (result.next()) {
                            portId = result.getInt("port_id");
                        }
                    }
                }


                if (portId != null) {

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
                            vehicleId + " started charging at Port " + portId
                    );

                    connection.commit();

                    Vehicle vehicle = new Vehicle(vehicleId);
                    ChargingPoint chargingPoint = new ChargingPoint(portId);

                    chargingExecutor.submit(
                            new ChargingTask(vehicle, chargingPoint)
                    );

                    Map<String, Object> response = new LinkedHashMap<>();

                    response.put("message", "realsystem.Vehicle assigned successfully.");
                    response.put("vehicleId", vehicleId);
                    response.put("portId", portId);
                    response.put("chargingType", chargingType);
                    response.put("status", "Charging");

                    sendJson(exchange, 201, response);

                } else {

                    String queuePositionSql = """
                            SELECT COALESCE(MAX(queue_position), 0) + 1
                            AS next_position
                            FROM waiting_queue
                            """;

                    int queuePosition;

                    try (PreparedStatement statement =
                                 connection.prepareStatement(queuePositionSql);
                         ResultSet result = statement.executeQuery()) {

                        result.next();
                        queuePosition = result.getInt("next_position");
                    }


                    String insertQueueSql = """
                            INSERT INTO waiting_queue
                            (vehicle_id, queue_position, preferred_charging_type)
                            VALUES (?, ?, ?)
                            """;

                    try (PreparedStatement statement =
                                 connection.prepareStatement(insertQueueSql)) {

                        statement.setString(1, vehicleId);
                        statement.setInt(2, queuePosition);
                        statement.setString(3, chargingType);
                        statement.executeUpdate();
                    }

                    StationActivity.record(
                            connection,
                            vehicleId,
                            "QUEUE_JOINED",
                            vehicleId + " joined the waiting queue at position "
                                    + queuePosition
                    );

                    connection.commit();

                    Map<String, Object> response = new LinkedHashMap<>();

                    response.put("message", "realsystem.Vehicle added to waiting queue.");
                    response.put("vehicleId", vehicleId);
                    response.put("queuePosition", queuePosition);
                    response.put("chargingType", chargingType);
                    response.put("status", "Waiting");

                    sendJson(exchange, 201, response);
                }

            } catch (Exception e) {

                connection.rollback();
                throw e;
            }
        }
    }


    private static void recoverChargingSessions() throws SQLException {

        String sql = """
            SELECT vehicle_id, port_id, charging_progress
            FROM charging_sessions
            WHERE session_status = 'Charging'
            ORDER BY port_id
            """;

        try (Connection connection = DatabaseConnection.getConnection()) {

            if (connection == null) {
                throw new SQLException("Database connection unavailable.");
            }

            try (PreparedStatement statement =
                         connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    String vehicleId = result.getString("vehicle_id");
                    int portId = result.getInt("port_id");
                    int progress = result.getInt("charging_progress");

                    System.out.println(
                            "Recovering " + vehicleId
                                    + " at Port " + portId
                                    + " from " + progress + "%"
                    );

                    Vehicle vehicle = new Vehicle(vehicleId);
                    ChargingPoint chargingPoint = new ChargingPoint(portId);

                    chargingExecutor.submit(
                            new ChargingTask(
                                    vehicle,
                                    chargingPoint,
                                    progress
                            )
                    );
                }
            }
        }
    }



    private static Map<String, Object> getDashboardData()
            throws SQLException {

        Map<String, Object> data = new LinkedHashMap<>();

        String countSql = """
            SELECT
                (SELECT COUNT(*) FROM vehicles) AS total_vehicles,
                (SELECT COUNT(*) FROM charging_ports) AS total_ports,
                (SELECT COUNT(*) FROM charging_ports
                    WHERE port_status = 'Available') AS available_ports,
                (SELECT COUNT(*) FROM charging_sessions
                    WHERE session_status = 'Charging') AS active_sessions,
                (SELECT COUNT(*) FROM waiting_queue) AS waiting_vehicles
            """;

        String portSql = """
            SELECT
                cp.port_id,
                cp.port_status,
                cp.charging_type,
                cs.vehicle_id,
                COALESCE(cs.charging_progress, 0) AS charging_progress
            FROM charging_ports cp
            LEFT JOIN charging_sessions cs
                ON cp.port_id = cs.port_id
                AND cs.session_status = 'Charging'
            ORDER BY cp.port_id
            """;

        String queueSql = """
            SELECT
                wq.queue_id,
                wq.vehicle_id,
                wq.queue_position,
                wq.preferred_charging_type,
                v.vehicle_type
            FROM waiting_queue wq
            LEFT JOIN vehicles v
                ON wq.vehicle_id = v.vehicle_id
            ORDER BY wq.queue_position
            """;

        String portHistorySql = """
            SELECT
                session_id,
                vehicle_id,
                port_id,
                session_status,
                start_time,
                end_time
            FROM charging_sessions
            ORDER BY start_time DESC
            """;

        Connection connection = DatabaseConnection.getConnection();

        if (connection == null) {
            throw new SQLException("Unable to connect to the database.");
        }

        try (connection) {

            // 1. Retrieve dashboard statistics
            try (PreparedStatement statement =
                         connection.prepareStatement(countSql);
                 ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    data.put("totalVehicles",
                            result.getInt("total_vehicles"));
                    data.put("totalPorts",
                            result.getInt("total_ports"));
                    data.put("availablePorts",
                            result.getInt("available_ports"));
                    data.put("activeSessions",
                            result.getInt("active_sessions"));
                    data.put("waitingVehicles",
                            result.getInt("waiting_vehicles"));
                }
            }

            // 2. Retrieve charging port information
            List<Map<String, Object>> ports = new ArrayList<>();

            try (PreparedStatement statement =
                         connection.prepareStatement(portSql);
                 ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    Map<String, Object> port = new LinkedHashMap<>();

                    port.put("portId", result.getInt("port_id"));
                    port.put("portStatus", result.getString("port_status"));
                    port.put("chargingType", result.getString("charging_type"));
                    port.put("vehicleId", result.getString("vehicle_id"));
                    port.put("chargingProgress",
                            result.getInt("charging_progress"));

                    ports.add(port);
                }
            }

            data.put("ports", ports);

            // 3. Retrieve charging history for each port
            Map<Integer, List<Map<String, Object>>> portHistories =
                    new LinkedHashMap<>();

            Map<Integer, Integer> portAssignmentCounts =
                    new LinkedHashMap<>();

            Map<Integer, java.util.Set<String>> portUniqueVehicles =
                    new LinkedHashMap<>();

            try (PreparedStatement statement =
                         connection.prepareStatement(portHistorySql);
                 ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    int portId = result.getInt("port_id");

                    Map<String, Object> history = new LinkedHashMap<>();

                    history.put("sessionId", result.getInt("session_id"));
                    history.put("vehicleId", result.getString("vehicle_id"));
                    history.put("sessionStatus", result.getString("session_status"));

                    java.sql.Timestamp startTime =
                            result.getTimestamp("start_time");

                    java.sql.Timestamp endTime =
                            result.getTimestamp("end_time");

                    history.put("startTime",
                            startTime != null ? startTime.toString() : null);

                    history.put("endTime",
                            endTime != null ? endTime.toString() : null);

                    portHistories
                            .computeIfAbsent(portId, k -> new ArrayList<>())
                            .add(history);

                    portAssignmentCounts.merge(portId, 1, Integer::sum);

                    portUniqueVehicles
                            .computeIfAbsent(portId, k -> new java.util.HashSet<>())
                            .add(result.getString("vehicle_id"));
                }
            }

            // 3.1 Attach history and statistics to each port
            for (Map<String, Object> port : ports) {

                int portId = (int) port.get("portId");

                port.put("totalAssignments",
                        portAssignmentCounts.getOrDefault(portId, 0));

                port.put("uniqueVehicles",
                        portUniqueVehicles.getOrDefault(
                                portId, java.util.Collections.emptySet()
                        ).size());

                port.put("history",
                        portHistories.getOrDefault(
                                portId, new ArrayList<>()
                        ));
            }

            // 4. Retrieve waiting queue information
            List<Map<String, Object>> waitingQueue = new ArrayList<>();

            try (PreparedStatement statement =
                         connection.prepareStatement(queueSql);
                 ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    Map<String, Object> vehicle = new LinkedHashMap<>();

                    vehicle.put("queueId", result.getInt("queue_id"));
                    vehicle.put("vehicleId", result.getString("vehicle_id"));
                    vehicle.put("queuePosition",
                            result.getInt("queue_position"));
                    vehicle.put("vehicleType",
                            result.getString("vehicle_type"));
                    vehicle.put("chargingType",
                            result.getString("preferred_charging_type"));

                    waitingQueue.add(vehicle);
                }
            }

            data.put("waitingQueue", waitingQueue);
        }


        List<Map<String, Object>> activities = new ArrayList<>();

        String activitySql = """
        SELECT
            activity_id,
            vehicle_id,
            activity_type,
            description,
            created_at
        FROM station_activities
        ORDER BY created_at DESC, activity_id DESC
        """;

        try (Connection activityConnection = DatabaseConnection.getConnection()) {

            if (activityConnection == null) {
                throw new SQLException("Database connection unavailable.");
            }

            try (PreparedStatement statement =
                         activityConnection.prepareStatement(activitySql);
                 ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    Map<String, Object> activity = new LinkedHashMap<>();

                    activity.put("activityId", result.getInt("activity_id"));
                    activity.put("vehicleId", result.getString("vehicle_id"));
                    activity.put("activityType", result.getString("activity_type"));
                    activity.put("description", result.getString("description"));
                    activity.put("createdAt", result.getTimestamp("created_at").toString());

                    activities.add(activity);
                }
            }
        }

        data.put("activities", activities);


        return data;
    }


    public static void submitChargingTask(
            Vehicle vehicle,
            ChargingPoint chargingPoint
    ) {

        chargingExecutor.submit(
                new ChargingTask(vehicle, chargingPoint)
        );
    }


}
