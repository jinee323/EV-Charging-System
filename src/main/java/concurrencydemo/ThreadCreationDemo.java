package concurrencydemo;

import realsystem.ChargingPoint;
import realsystem.Vehicle;

public class ThreadCreationDemo {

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
                                + " | Thread: "
                                + Thread.currentThread().getName()
                );

                for (int progress = 20; progress <= 100; progress += 20) {

                    System.out.println(
                            vehicle.getVehicleId()
                                    + " | Port "
                                    + chargingPoint.getPortId()
                                    + " | Charging Progress: "
                                    + progress + "%"
                                    + " | Thread: "
                                    + Thread.currentThread().getName()
                    );

                    Thread.sleep(1000);

                    Thread.yield();
                }

                System.out.println(
                        vehicle.getVehicleId()
                                + " completed charging at Port "
                                + chargingPoint.getPortId()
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

        thread1.setPriority(Thread.MAX_PRIORITY);
        thread2.setPriority(Thread.NORM_PRIORITY);
        thread3.setPriority(Thread.MIN_PRIORITY);

        System.out.println("EV Charging Station Started");

        System.out.println("Thread 1 Priority: " + thread1.getPriority());
        System.out.println("Thread 2 Priority: " + thread2.getPriority());
        System.out.println("Thread 3 Priority: " + thread3.getPriority());

        thread1.start();
        thread2.start();
        thread3.start();

        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        thread3.interrupt();
    }
}
