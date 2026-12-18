package edu.course.lab08;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

public final class ExecutorPreparation {

    public List<Integer> run() throws InterruptedException, ExecutionException {
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            List<Callable<Integer>> tasks = List.of(
                    () -> 10,
                    () -> 20,
                    () -> 30
            );

            List<Future<Integer>> futures = new ArrayList<>();
            for (Callable<Integer> task : tasks) {
                futures.add(executor.submit(task));
            }

            List<Integer> result = new ArrayList<>();
            for (Future<Integer> future : futures) {
                result.add(future.get());
            }

            return result;
        } finally {
            executor.shutdown();
        }

    }
}
