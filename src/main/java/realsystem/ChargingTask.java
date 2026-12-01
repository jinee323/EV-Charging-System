package realsystem;

public class ChargingTask implements Runnable {

    private Vehicle vehicle;
    private ChargingPoint chargingPoint;
    private int initialProgress;

    private static final int MAX_RETRIES = 5;
    private static final int RETRY_DELAY = 5000;

    public ChargingTask(Vehicle vehicle, ChargingPoint chargingPoint) {
        this(vehicle, chargingPoint, 0);
    }

    public ChargingTask(
            Vehicle vehicle,
            ChargingPoint chargingPoint,
            int initialProgress
    ) {
        this.vehicle = vehicle;
        this.chargingPoint = chargingPoint;
        this.initialProgress = Math.max(0, Math.min(initialProgress, 100));
    }

    @Override
    public void run() {

        System.out.println(
                vehicle.getVehicleId() + " started or resumed charging at Port "
                        + chargingPoint.getPortId()
                        + " | Thread: " + Thread.currentThread().getName()
        );

        try {

            for (int progress = initialProgress; progress <= 100; progress += 20) {

                updateProgress(progress);

                System.out.println(
                        vehicle.getVehicleId()
                                + " | Port " + chargingPoint.getPortId()
                                + " | Charging Progress: " + progress + "%"
                                + " | Thread: " + Thread.currentThread().getName()
                );

                if (progress == 100) {
                    break;
                }

                Thread.sleep(60000);
                Thread.yield();
            }

            Vehicle nextVehicle = QueueManager.completeAndPromote(
                    vehicle,
                    chargingPoint
            );

            System.out.println(
                    vehicle.getVehicleId() + " completed charging at Port "
                            + chargingPoint.getPortId()
            );

            if (nextVehicle != null) {

                System.out.println(
                        nextVehicle.getVehicleId()
                                + " was taken from the waiting queue."
                );

                DashboardServer.submitChargingTask(
                        nextVehicle,
                        chargingPoint
                );
            }

        } catch (InterruptedException e) {

            System.out.println(
                    vehicle.getVehicleId() + " charging was interrupted."
            );

            Thread.currentThread().interrupt();

        } catch (Exception e) {

            System.out.println(
                    vehicle.getVehicleId() + " charging task failed."
            );

            e.printStackTrace();
        }
    }

    private void updateProgress(int progress) throws Exception {

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {

            try (java.sql.Connection connection =
                         DatabaseConnection.getConnection()) {

                if (connection == null) {
                    throw new java.sql.SQLException(
                            "Database connection is unavailable."
                    );
                }

                String sql = """
                        UPDATE charging_sessions
                        SET charging_progress = ?
                        WHERE vehicle_id = ?
                        AND port_id = ?
                        AND session_status = 'Charging'
                        """;

                try (java.sql.PreparedStatement statement =
                             connection.prepareStatement(sql)) {

                    statement.setInt(1, progress);
                    statement.setString(2, vehicle.getVehicleId());
                    statement.setInt(3, chargingPoint.getPortId());

                    int rowsUpdated = statement.executeUpdate();

                    if (rowsUpdated != 1) {
                        throw new java.sql.SQLException(
                                "Charging session could not be updated."
                        );
                    }

                    return;
                }

            } catch (java.sql.SQLException e) {

                System.out.println(
                        vehicle.getVehicleId()
                                + " database update failed. Attempt "
                                + attempt + " of " + MAX_RETRIES
                );

                if (attempt == MAX_RETRIES) {
                    throw e;
                }

                Thread.sleep(RETRY_DELAY);
            }
        }
    }
}
