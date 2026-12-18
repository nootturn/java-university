package edu.course.lab08;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

/** Учебный каркас: оба метода реализует студент в ЛР 8. */
public final class BatchProcessor<T, R> {

    public List<TaskResult<R>> processSequentially(
            List<T> inputs,
            TaskFunction<T, R> function) {

        Objects.requireNonNull(inputs);
        Objects.requireNonNull(function);

        List<TaskResult<R>> results = new ArrayList<>();

        for (int i = 0; i < inputs.size(); i++) {

            if (Thread.currentThread().isInterrupted()) {
                throw new IllegalStateException(
                        "Sequential processing interrupted"
                );
            }

            try {
                R value = function.apply(inputs.get(i));

                results.add(TaskResult.success(i, value));

            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();

                throw new IllegalStateException(
                        "Sequential processing interrupted", ex
                );

            } catch (Exception ex) {
                results.add(TaskResult.failure(i, ex));
            }
        }

        return results;
    }

    public List<TaskResult<R>> processConcurrently(
            List<T> inputs,
            TaskFunction<T, R> function,
            ExecutorService executor) throws InterruptedException {

        Objects.requireNonNull(inputs);
        Objects.requireNonNull(function);
        Objects.requireNonNull(executor);

        List<Future<TaskResult<R>>> futures = new ArrayList<>();

        // Отправка задач на выполнение
        for (int i = 0; i < inputs.size(); i++) {

            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException();
            }

            final int index = i;
            final T input = inputs.get(i);

            Callable<TaskResult<R>> task = () -> {
                try {
                    R value = function.apply(input);

                    return TaskResult.success(index, value);

                } catch (InterruptedException ex) {
                    throw ex;

                } catch (Exception ex) {
                    return TaskResult.failure(index, ex);
                }
            };

            futures.add(executor.submit(task));
        }

        List<TaskResult<R>> results = new ArrayList<>();

        // Получение результатов в порядке отправки
        for (Future<TaskResult<R>> future : futures) {
            try {
                results.add(future.get());

            } catch (ExecutionException ex) {
                Throwable cause = ex.getCause();

                if (cause instanceof InterruptedException interrupted) {
                    throw interrupted;
                }

                if (cause instanceof Error error) {
                    throw error;
                }

                throw new IllegalStateException(
                        "Unexpected task failure", cause
                );
            }
        }

        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException();
        }

        return results;
    }
}
