package concurrencydemo;

//In our actual EV Charging Station system, we use database transactions and row-level locking to prevent conflicts when multiple charging tasks update shared database records.
//For the synchronization demonstration, we use Java's synchronized keyword to show how multiple threads can safely access a shared resource.
public class SynchronizationDemo {

    static class ChargingStation {

        private int availableSlots = 5;

        public synchronized void occupySlot(String vehicleId) {

            if (availableSlots > 0) {

                System.out.println(vehicleId + " is occupying a charging slot.");

                availableSlots--;

                System.out.println("Available slots: " + availableSlots);

            } else {

                System.out.println(vehicleId + " cannot charge. No slots available.");
            }
        }

        public int getAvailableSlots() {
            return availableSlots;
        }
    }

    public static void main(String[] args) {

        ChargingStation station = new ChargingStation();

        Thread thread1 = new Thread(() -> {

            station.occupySlot("EV-1001");

        }, "Charging-Thread-1");

        Thread thread2 = new Thread(() -> {

            station.occupySlot("EV-1002");

        }, "Charging-Thread-2");

        Thread thread3 = new Thread(() -> {

            station.occupySlot("EV-1003");

        }, "Charging-Thread-3");

        Thread thread4 = new Thread(() -> {

            station.occupySlot("EV-1004");

        }, "Charging-Thread-4");

        Thread thread5 = new Thread(() -> {

            station.occupySlot("EV-1005");

        }, "Charging-Thread-5");

        Thread thread6 = new Thread(() -> {

            station.occupySlot("EV-1006");

        }, "Charging-Thread-6");

        thread1.start();
        thread2.start();
        thread3.start();
        thread4.start();
        thread5.start();
        thread6.start();

        try {

            thread1.join();
            thread2.join();
            thread3.join();
            thread4.join();
            thread5.join();
            thread6.join();

            System.out.println("Final available slots: " + station.getAvailableSlots());

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();
        }
    }
}
