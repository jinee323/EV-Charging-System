package concurrencydemo;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class ParallelStreamProcessor {

    static class ChargingRecord {

        private String vehicleId;
        private double energyUsed;
        private String status;

        public ChargingRecord(String vehicleId, double energyUsed, String status) {
            this.vehicleId = vehicleId;
            this.energyUsed = energyUsed;
            this.status = status;
        }

        public String getVehicleId() {
            return vehicleId;
        }

        public double getEnergyUsed() {
            return energyUsed;
        }

        public String getStatus() {
            return status;
        }
    }

    public static void main(String[] args) {

        List<ChargingRecord> records = IntStream.range(0, 100000)
                .mapToObj(i -> new ChargingRecord(
                        "EV-" + (i + 1),
                        (i % 50) + 10,
                        i % 5 == 0 ? "Waiting" : "Completed"
                ))
                .toList();

        System.out.println("Total charging records: " + records.size());

//        System.out.println("\n===== DECOMPOSITION AND PARALLEL PROCESSING =====");
//
//        Set<String> threadNames = ConcurrentHashMap.newKeySet();
//
//        records.parallelStream().forEach(record ->
//                threadNames.add(Thread.currentThread().getName())
//        );
//
//        System.out.println("Worker threads used:");
//
//        threadNames.forEach(System.out::println);

//        System.out.println("\n===== DECOMPOSITION AND PARALLEL PROCESSING =====");
//
//        Set<String> threadNames = ConcurrentHashMap.newKeySet();
//
//        records.parallelStream().forEach(record -> {
//
//            String threadName = Thread.currentThread().getName();
//
//            threadNames.add(threadName);
//
//            if (record.getVehicleId().endsWith("1")) {
//
//                System.out.println(
//                        threadName + " is processing " + record.getVehicleId()
//                );
//            }
//        });
//
//        System.out.println("\nTotal threads involved: " + threadNames.size());
//
//        //this above is showing the real progress

        System.out.println("\n===== DECOMPOSITION AND PARALLEL PROCESSING =====");

        Set<String> threadNames = ConcurrentHashMap.newKeySet();

        Map<String, AtomicInteger> threadRecordCount = new ConcurrentHashMap<>();

        records.parallelStream().forEach(record -> {

            String threadName = Thread.currentThread().getName();

            threadNames.add(threadName);

            threadRecordCount
                    .computeIfAbsent(threadName, key -> new AtomicInteger(0))
                    .incrementAndGet();

            if (record.getVehicleId().equals("EV-1") ||
                    record.getVehicleId().equals("EV-100") ||
                    record.getVehicleId().equals("EV-1000") ||
                    record.getVehicleId().equals("EV-10000")) {

                System.out.println(
                        threadName + " is processing " + record.getVehicleId()
                );
            }
        });

        System.out.println("\n===== THREAD DISTRIBUTION SUMMARY =====");

        threadRecordCount.forEach((thread, count) -> {

            System.out.println(
                    thread + " processed " + count.get() + " records"
            );
        });

        System.out.println("\nTotal records processed: " +
                threadRecordCount.values().stream()
                        .mapToInt(AtomicInteger::get)
                        .sum());

        System.out.println("Total threads involved: " + threadNames.size());

        System.out.println("\n===== STREAM PIPELINE AND REDUCTION =====");

        System.out.println("Pipeline: Source -> Filter -> Map -> Reduce");

        double sequentialResult = records.stream()
                .filter(record -> record.getStatus().equals("Completed"))
                .mapToDouble(record -> calculateProcessingValue(record.getEnergyUsed()))
                .reduce(0.0, Double::sum);

        double parallelResult = records.parallelStream()
                .filter(record -> record.getStatus().equals("Completed"))
                .mapToDouble(record -> calculateProcessingValue(record.getEnergyUsed()))
                .reduce(0.0, Double::sum);

        System.out.println("Sequential result: " + sequentialResult);
        System.out.println("Parallel result: " + parallelResult);

        System.out.println("\n===== PERFORMANCE COMPARISON =====");

        for (int i = 0; i < 2; i++) {
            calculateSequential(records);
            calculateParallel(records);
        }

        long sequentialStart = System.nanoTime();

        double sequentialTimeResult = calculateSequential(records);

        long sequentialEnd = System.nanoTime();

        long parallelStart = System.nanoTime();

        double parallelTimeResult = calculateParallel(records);

        long parallelEnd = System.nanoTime();

        long sequentialTime = sequentialEnd - sequentialStart;
        long parallelTime = parallelEnd - parallelStart;

        System.out.println("Sequential processing time: "
                + sequentialTime / 1_000_000.0 + " ms");

        System.out.println("Parallel processing time: "
                + parallelTime / 1_000_000.0 + " ms");

        System.out.println("Sequential result: " + sequentialTimeResult);
        System.out.println("Parallel result: " + parallelTimeResult);

        if (parallelTime < sequentialTime) {
            System.out.println("Parallel processing was faster.");
        } else {
            System.out.println("Sequential processing was faster.");
        }

        System.out.println("\nAll processing completed.");
    }

    public static double calculateSequential(List<ChargingRecord> records) {

        return records.stream()
                .filter(record -> record.getStatus().equals("Completed"))
                .mapToDouble(record -> calculateProcessingValue(record.getEnergyUsed()))
                .reduce(0.0, Double::sum);
    }

    public static double calculateParallel(List<ChargingRecord> records) {

        return records.parallelStream()
                .filter(record -> record.getStatus().equals("Completed"))
                .mapToDouble(record -> calculateProcessingValue(record.getEnergyUsed()))
                .reduce(0.0, Double::sum);
    }

    public static double calculateProcessingValue(double energyUsed) {

        double result = 0;

        for (int i = 1; i <= 300; i++) {
            result += Math.sqrt(energyUsed * i + 1);
        }

        return result;
    }
}
