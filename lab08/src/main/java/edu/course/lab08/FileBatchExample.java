package edu.course.lab08;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class FileBatchExample {

    public List<TaskResult<Integer>> countFiles(
            List<Path> paths) throws InterruptedException {

        ExecutorService executor = Executors.newFixedThreadPool(2);

        BatchProcessor<Path, Integer> processor = new BatchProcessor<>();

        TaskRecordCounter counter = new TaskRecordCounter();

        try {

            return processor.processConcurrently(
                    paths,
                    counter::count,
                    executor
            );

        } finally {
            executor.shutdown();

            try {
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }

            } catch (InterruptedException ex) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
                throw ex;
            }
        }
    }
}