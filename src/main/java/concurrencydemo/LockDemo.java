package concurrencydemo;
//In concurrencydemo.LockDemo.java, I use the Lock interface and ReentrantLock class to control access to the shared charging station resource.
//The lock() method acquires the lock before updating the available charging slots, while unlock() releases it in the finally block.
//This ensures that only one thread can update the shared resource at a time.
//In our actual EV Charging Station system, we use PostgreSQL row-level locking to coordinate concurrent database operations.

import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public class LockDemo {

    static class ChargingStation {

        private int availableSlots = 5;

        private final Lock lock = new ReentrantLock();

        public void occupySlot(String vehicleId) {

            lock.lock();

            try {

                if (availableSlots > 0) {

                    System.out.println(vehicleId + " is occupying a charging slot.");

                    availableSlots--;

                    System.out.println("Available slots: " + availableSlots);

                } else {

                    System.out.println(vehicleId + " cannot charge. No slots available.");
                }

            } finally {

                lock.unlock();
            }
        }

        public int getAvailableSlots() {
            return availableSlots;
        }
    }

    public static void main(String[] args) {

        ChargingStation station = new ChargingStation();

        Thread thread1 = new Thread(() -> station.occupySlot("EV-1001"));
        Thread thread2 = new Thread(() -> station.occupySlot("EV-1002"));
        Thread thread3 = new Thread(() -> station.occupySlot("EV-1003"));
        Thread thread4 = new Thread(() -> station.occupySlot("EV-1004"));
        Thread thread5 = new Thread(() -> station.occupySlot("EV-1005"));
        Thread thread6 = new Thread(() -> station.occupySlot("EV-1006"));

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
