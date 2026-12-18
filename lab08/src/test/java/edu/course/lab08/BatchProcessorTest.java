package edu.course.lab08;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class BatchProcessorTest {

    @TempDir
    Path dir;

    @Test
    void preparationTest() throws Exception {

        ExecutorPreparation preparation = new ExecutorPreparation();

        assertEquals(
                List.of(10, 20, 30),
                preparation.run()
        );
    }

    @Test
    void emptyInputTest() throws InterruptedException {

        BatchProcessor<Integer, Integer> processor =
                new BatchProcessor<>();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            assertTrue(
                    processor.processSequentially(
                            List.of(), n -> n
                    ).isEmpty()
            );

            assertTrue(
                    processor.processConcurrently(
                            List.of(), n -> n, executor
                    ).isEmpty()
            );

        } finally {
            executor.shutdown();
        }
    }

    @Test
    void sequentialProcessingTest() {

        BatchProcessor<Integer, Integer> processor =
                new BatchProcessor<>();

        List<Integer> input = new ArrayList<>(
                List.of(1, 2, 3)
        );

        List<Integer> before = new ArrayList<>(input);

        List<TaskResult<Integer>> results =
                processor.processSequentially(
                        input, n -> n * 10
                );

        assertEquals(3, results.size());

        assertEquals(10, results.get(0).value());
        assertEquals(20, results.get(1).value());
        assertEquals(30, results.get(2).value());

        assertEquals(before, input);
    }

    @Test
    void sequentialErrorTest() {

        BatchProcessor<Integer, Integer> processor =
                new BatchProcessor<>();

        List<TaskResult<Integer>> results =
                processor.processSequentially(
                        List.of(1, 2, 3),
                        number -> {
                            if (number == 2) {
                                throw new IllegalArgumentException(
                                        "Invalid number"
                                );
                            }

                            return number * 10;
                        }
                );

        assertEquals(3, results.size());

        assertTrue(results.get(0).isSuccess());
        assertEquals(10, results.get(0).value());

        assertFalse(results.get(1).isSuccess());
        assertEquals(1, results.get(1).index());

        assertInstanceOf(
                IllegalArgumentException.class,
                results.get(1).error()
        );

        assertTrue(results.get(2).isSuccess());
        assertEquals(30, results.get(2).value());
    }

    @Test
    @Timeout(10)
    void concurrentProcessingKeepsOrder()
            throws InterruptedException {

        ExecutorService executor = Executors.newFixedThreadPool(2);

        BatchProcessor<Integer, Integer> processor =
                new BatchProcessor<>();

        CountDownLatch thirdStarted = new CountDownLatch(1);

        List<Integer> input = new ArrayList<>(
                List.of(1, 2, 3)
        );

        List<Integer> before = new ArrayList<>(input);

        try {
            List<TaskResult<Integer>> results =
                    processor.processConcurrently(
                            input,
                            number -> {
                                if (number == 1) {
                                    if (!thirdStarted.await(
                                            5, TimeUnit.SECONDS)) {

                                        throw new IllegalStateException(
                                                "Third task did not start"
                                        );
                                    }
                                }

                                if (number == 3) {
                                    thirdStarted.countDown();
                                }

                                return number * 10;
                            },
                            executor
                    );

            assertEquals(3, results.size());

            for (int i = 0; i < results.size(); i++) {
                assertTrue(results.get(i).isSuccess());
                assertEquals(i, results.get(i).index());
                assertEquals((i + 1) * 10, results.get(i).value());
            }

            assertEquals(before, input);
            assertFalse(executor.isShutdown());

        } finally {
            executor.shutdown();

            assertTrue(
                    executor.awaitTermination(5, TimeUnit.SECONDS)
            );
        }

        assertTrue(executor.isTerminated());
    }

    @Test
    @Timeout(10)
    void concurrentErrorTest() throws InterruptedException {

        ExecutorService executor = Executors.newFixedThreadPool(2);

        BatchProcessor<Integer, Integer> processor =
                new BatchProcessor<>();

        try {
            List<TaskResult<Integer>> results =
                    processor.processConcurrently(
                            List.of(1, 2, 3),
                            number -> {
                                if (number == 2) {
                                    throw new IOException("Invalid data");
                                }

                                return number;
                            },
                            executor
                    );

            assertEquals(3, results.size());

            assertTrue(results.get(0).isSuccess());
            assertEquals(1, results.get(0).value());

            assertFalse(results.get(1).isSuccess());
            assertEquals(1, results.get(1).index());

            assertInstanceOf(
                    IOException.class,
                    results.get(1).error()
            );

            assertTrue(results.get(2).isSuccess());
            assertEquals(3, results.get(2).value());

        } finally {
            executor.shutdown();
        }
    }

    @Test
    @Timeout(10)
    void fileProcessingTest() throws Exception {

        Path first = dir.resolve("first.txt");
        Path second = dir.resolve("second.txt");
        Path missing = dir.resolve("missing.txt");

        Files.write(
                first,
                List.of(
                        "id;title;category;estimatedHours;status",
                        "T-1;Login;backend;5;TODO",
                        "T-2;Menu;frontend;3;DONE",
                        "T-3;Database;backend;-2;TODO"
                ),
                StandardCharsets.UTF_8
        );

        Files.write(
                second,
                List.of(
                        "id;title;category;estimatedHours;status",
                        "T-4;Testing;qa;4;READY"
                ),
                StandardCharsets.UTF_8
        );

        FileBatchExample example = new FileBatchExample();

        List<TaskResult<Integer>> results =
                example.countFiles(
                        List.of(first, missing, second)
                );

        assertEquals(3, results.size());

        assertTrue(results.get(0).isSuccess());
        assertEquals(2, results.get(0).value());

        assertFalse(results.get(1).isSuccess());
        assertInstanceOf(
                IOException.class,
                results.get(1).error()
        );

        assertTrue(results.get(2).isSuccess());
        assertEquals(1, results.get(2).value());
    }

    @Test
    void sequentialInterruptionTest() {

        BatchProcessor<Integer, Integer> processor =
                new BatchProcessor<>();

        try {
            assertThrows(
                    IllegalStateException.class,
                    () -> processor.processSequentially(
                            List.of(1),
                            n -> {
                                throw new InterruptedException();
                            }
                    )
            );

            assertTrue(Thread.currentThread().isInterrupted());

        } finally {
            Thread.interrupted();
        }
    }

    @Test
    @Timeout(10)
    void concurrentInterruptionTest() {

        ExecutorService executor =
                Executors.newSingleThreadExecutor();

        BatchProcessor<Integer, Integer> processor =
                new BatchProcessor<>();

        try {
            assertThrows(
                    InterruptedException.class,
                    () -> processor.processConcurrently(
                            List.of(1),
                            n -> {
                                throw new InterruptedException();
                            },
                            executor
                    )
            );

            assertFalse(executor.isShutdown());

        } finally {
            executor.shutdown();
        }
    }
}