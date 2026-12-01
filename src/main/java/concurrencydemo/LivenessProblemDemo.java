package concurrencydemo;
//In our concurrencydemo.LivenessProblemDemo.java, we demonstrate a deadlock situation where two threads hold different resources and wait for each other to release them.
//As a result, neither thread can continue executing.
//In our actual EV Charging Station system, we use PostgreSQL row-level locking with FOR UPDATE SKIP LOCKED to coordinate concurrent database access and reduce waiting conflicts.
//This helps manage concurrency, although it does not eliminate every possible deadlock.

public class LivenessProblemDemo {

    private static final Object port1 = new Object();
    private static final Object port2 = new Object();

    public static void main(String[] args) {

        Thread thread1 = new Thread(() -> {

            synchronized (port1) {

                System.out.println("Thread 1 locked Port 1");

                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }

                System.out.println("Thread 1 waiting for Port 2");

                synchronized (port2) {
                    System.out.println("Thread 1 locked Port 2");
                }
            }

        }, "Charging-Thread-1");

        Thread thread2 = new Thread(() -> {

            synchronized (port2) {

                System.out.println("Thread 2 locked Port 2");

                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }

                System.out.println("Thread 2 waiting for Port 1");

                synchronized (port1) {
                    System.out.println("Thread 2 locked Port 1");
                }
            }

        }, "Charging-Thread-2");

        thread1.start();
        thread2.start();
    }
}
