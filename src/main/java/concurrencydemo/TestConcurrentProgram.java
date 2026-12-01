package concurrencydemo;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.IntStream;

public class TestConcurrentProgram {

    static class SynchronizedCounter {
        private int count = 0;

        public synchronized void increment() {
            count++;
        }

        public synchronized int getCount() {
            return count;
        }
    }

    static class LockCounter {
        private int count = 0;
        private final Lock lock = new ReentrantLock();

        public void increment() {
            lock.lock();
            try {
                count++;
            } finally {
                lock.unlock();
            }
        }

        public int getCount() {
            lock.lock();
            try {
                return count;
            } finally {
                lock.unlock();
            }
        }
    }

    public static void main(String[] args) throws InterruptedException {

        System.out.println("========================================");
        System.out.println(" EV CHARGING SYSTEM - CONCURRENCY TEST ");
        System.out.println("========================================");

        testThreadCreation();

        testThreadInfluencing();

        testThreadJoining();

        testDeadlock();

        testSynchronization();

        testLockInterface();

        testParallelStreams();

        System.out.println("\n========================================");
        System.out.println(" ALL CONCURRENCY TESTS COMPLETED");
        System.out.println("========================================");
    }

    public static void testThreadCreation() throws InterruptedException {

        System.out.println("\n===== A. THREAD CREATION AND RUNNABLE =====");

        Runnable chargingTask = () -> {
            System.out.println(
                    Thread.currentThread().getName()
                            + " is processing a charging task."
            );
        };

        Thread worker1 = new Thread(chargingTask, "Charging-Worker-1");
        Thread worker2 = new Thread(chargingTask, "Charging-Worker-2");

        worker1.start();
        worker2.start();

        worker1.join();
        worker2.join();

        System.out.println("Thread creation test completed.");
    }

    public static void testThreadInfluencing() throws InterruptedException {

        System.out.println("\n===== B. THREAD INFLUENCING =====");

        Runnable priorityTask = () -> {
            for (int i = 1; i <= 3; i++) {
                System.out.println(
                        Thread.currentThread().getName()
                                + " is executing task " + i
                                + " with priority "
                                + Thread.currentThread().getPriority()
                );

                Thread.yield();
            }
        };

        Thread lowPriority = new Thread(priorityTask, "Low-Priority-Thread");
        Thread highPriority = new Thread(priorityTask, "High-Priority-Thread");

        lowPriority.setPriority(Thread.MIN_PRIORITY);
        highPriority.setPriority(Thread.MAX_PRIORITY);

        lowPriority.start();
        highPriority.start();

        lowPriority.join();
        highPriority.join();

        Thread interruptibleWorker = new Thread(() -> {
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    System.out.println("Charging worker is running...");
                    Thread.sleep(200);
                }
            } catch (InterruptedException e) {
                System.out.println("Charging worker was interrupted.");
                Thread.currentThread().interrupt();
            }
        }, "Interruptible-Worker");

        interruptibleWorker.start();

        Thread.sleep(300);
        interruptibleWorker.interrupt();
        interruptibleWorker.join();

        System.out.println("Thread influencing test completed.");
    }

    public static void testThreadJoining() throws InterruptedException {

        System.out.println("\n===== C. JOINING THREADS =====");

        Thread charging1 = new Thread(() -> {
            System.out.println("realsystem.Vehicle EV-1001 charging...");
        });

        Thread charging2 = new Thread(() -> {
            System.out.println("realsystem.Vehicle EV-1002 charging...");
        });

        charging1.start();
        charging2.start();

        charging1.join();
        charging2.join();

        System.out.println("Main thread waited for both charging tasks.");
        System.out.println("Thread joining test completed.");
    }

    public static void testDeadlock() throws InterruptedException {

        System.out.println("\n===== D. LIVENESS PROBLEM - DEADLOCK =====");

        Object lockA = new Object();
        Object lockB = new Object();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Thread thread1 = new Thread(() -> {
            synchronized (lockA) {
                ready.countDown();

                try {
                    start.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }

                synchronized (lockB) {
                    System.out.println("Thread 1 acquired both locks.");
                }
            }
        }, "Deadlock-Thread-1");

        Thread thread2 = new Thread(() -> {
            synchronized (lockB) {
                ready.countDown();

                try {
                    start.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }

                synchronized (lockA) {
                    System.out.println("Thread 2 acquired both locks.");
                }
            }
        }, "Deadlock-Thread-2");

        thread1.setDaemon(true);
        thread2.setDaemon(true);

        thread1.start();
        thread2.start();

        if (!ready.await(2, TimeUnit.SECONDS)) {
            System.out.println("Deadlock demonstration could not be prepared.");
            return;
        }

        start.countDown();

        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();

        boolean deadlockDetected = false;

        for (int i = 0; i < 20; i++) {
            long[] deadlockedThreads = threadBean.findDeadlockedThreads();

            if (deadlockedThreads != null) {
                deadlockDetected = true;
                System.out.println("Deadlock detected!");
                System.out.println("Two threads are waiting for each other's locks.");
                break;
            }

            Thread.sleep(100);
        }

        if (!deadlockDetected) {
            System.out.println("No deadlock detected during this test.");
        }

        System.out.println("Deadlock test completed.");
    }

    public static void testSynchronization() throws InterruptedException {

        System.out.println("\n===== E. SYNCHRONIZATION =====");

        SynchronizedCounter counter = new SynchronizedCounter();

        int numberOfThreads = 4;
        int incrementsPerThread = 10000;

        Thread[] threads = new Thread[numberOfThreads];

        for (int i = 0; i < numberOfThreads; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < incrementsPerThread; j++) {
                    counter.increment();
                }
            });

            threads[i].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        int expected = numberOfThreads * incrementsPerThread;

        System.out.println("Expected counter value: " + expected);
        System.out.println("Actual counter value: " + counter.getCount());

        System.out.println(
                counter.getCount() == expected
                        ? "Synchronization test passed."
                        : "Synchronization test failed."
        );
    }

    public static void testLockInterface() throws InterruptedException {

        System.out.println("\n===== F. LOCK INTERFACE =====");

        LockCounter counter = new LockCounter();

        int numberOfThreads = 4;
        int incrementsPerThread = 10000;

        Thread[] threads = new Thread[numberOfThreads];

        for (int i = 0; i < numberOfThreads; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < incrementsPerThread; j++) {
                    counter.increment();
                }
            });

            threads[i].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        int expected = numberOfThreads * incrementsPerThread;

        System.out.println("Expected counter value: " + expected);
        System.out.println("Actual counter value: " + counter.getCount());

        System.out.println(
                counter.getCount() == expected
                        ? "Lock interface test passed."
                        : "Lock interface test failed."
        );
    }

    public static void testParallelStreams() {

        System.out.println("\n===== G. PARALLEL STREAMS =====");

        List<Integer> records = IntStream.rangeClosed(1, 100000)
                .boxed()
                .toList();

        System.out.println("Total charging records: " + records.size());

        Set<String> threadNames = ConcurrentHashMap.newKeySet();

        long sequentialResult = records.stream()
                .filter(record -> record % 5 != 0)
                .mapToLong(TestConcurrentProgram::calculateProcessingValue)
                .sum();

        long parallelResult = records.parallelStream()
                .peek(record ->
                        threadNames.add(Thread.currentThread().getName())
                )
                .filter(record -> record % 5 != 0)
                .mapToLong(TestConcurrentProgram::calculateProcessingValue)
                .sum();

        System.out.println("Sequential result: " + sequentialResult);
        System.out.println("Parallel result: " + parallelResult);

        System.out.println("\nThreads involved in parallel processing:");

        threadNames.forEach(System.out::println);

        System.out.println("Total threads involved: " + threadNames.size());

        for (int i = 0; i < 2; i++) {
            calculateSequential(records);
            calculateParallel(records);
        }

        long sequentialStart = System.nanoTime();
        calculateSequential(records);
        long sequentialEnd = System.nanoTime();

        long parallelStart = System.nanoTime();
        calculateParallel(records);
        long parallelEnd = System.nanoTime();

        double sequentialTime =
                (sequentialEnd - sequentialStart) / 1_000_000.0;

        double parallelTime =
                (parallelEnd - parallelStart) / 1_000_000.0;

        System.out.println("\nSequential processing time: "
                + sequentialTime + " ms");

        System.out.println("Parallel processing time: "
                + parallelTime + " ms");

        System.out.println(
                parallelTime < sequentialTime
                        ? "Parallel processing was faster."
                        : "Sequential processing was faster."
        );

        System.out.println("Parallel Streams test completed.");
    }

    public static long calculateSequential(List<Integer> records) {

        return records.stream()
                .filter(record -> record % 5 != 0)
                .mapToLong(TestConcurrentProgram::calculateProcessingValue)
                .sum();
    }

    public static long calculateParallel(List<Integer> records) {

        return records.parallelStream()
                .filter(record -> record % 5 != 0)
                .mapToLong(TestConcurrentProgram::calculateProcessingValue)
                .sum();
    }

    public static long calculateProcessingValue(int energyUsed) {

        long result = 0;

        for (int i = 1; i <= 100; i++) {
            result += (long) Math.sqrt(energyUsed * i + 1);
        }

        return result;
    }
}
