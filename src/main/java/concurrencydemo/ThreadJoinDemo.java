package concurrencydemo;
//In our concurrencydemo.ThreadJoinDemo.java, we use the join() method to make the main thread wait until all charging threads have completed their tasks.
//This ensures that the final message is displayed only after all vehicles finish charging.
//In our actual EV Charging Station system, we use ExecutorService to execute charging tasks independently, so the server does not need to wait for every charging task to finish.

import realsystem.ChargingPoint;
import realsystem.Vehicle;

public class ThreadJoinDemo {

    static class ChargingTask implements Runnable {

        private Vehicle vehicle;
        private ChargingPoint chargingPoint;

        public ChargingTask(Vehicle vehicle, ChargingPoint chargingPoint) {
            this.vehicle = vehicle;
            this.chargingPoint = chargingPoint;
        }

        @Override
        public void run() {

            try {

                System.out.println(
                        vehicle.getVehicleId()
                                + " started charging at Port "
                                + chargingPoint.getPortId()
                );

                for (int progress = 20; progress <= 100; progress += 20) {

                    System.out.println(
                            vehicle.getVehicleId()
                                    + " | Charging Progress: "
                                    + progress + "%"
                                    + " | Thread: "
                                    + Thread.currentThread().getName()
                    );

                    Thread.sleep(1000);
                }

                System.out.println(
                        vehicle.getVehicleId()
                                + " completed charging."
                );

            } catch (InterruptedException e) {

                System.out.println(
                        vehicle.getVehicleId() + " charging was interrupted."
                );

                Thread.currentThread().interrupt();
            }
        }
    }

    public static void main(String[] args) {

        Vehicle vehicle1 = new Vehicle("EV-1001");
        Vehicle vehicle2 = new Vehicle("EV-1002");
        Vehicle vehicle3 = new Vehicle("EV-1003");

        ChargingPoint port1 = new ChargingPoint(1);
        ChargingPoint port2 = new ChargingPoint(2);
        ChargingPoint port3 = new ChargingPoint(3);

        ChargingTask task1 = new ChargingTask(vehicle1, port1);
        ChargingTask task2 = new ChargingTask(vehicle2, port2);
        ChargingTask task3 = new ChargingTask(vehicle3, port3);

        Thread thread1 = new Thread(task1, "Charging-Thread-1");
        Thread thread2 = new Thread(task2, "Charging-Thread-2");
        Thread thread3 = new Thread(task3, "Charging-Thread-3");

        System.out.println("EV Charging Station Started");

        thread1.start();
        thread2.start();
        thread3.start();

        try {

            thread1.join();
            thread2.join();
            thread3.join();

            System.out.println("All vehicles have completed charging.");
            System.out.println("Main thread has finished waiting.");

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();
        }
    }
}
