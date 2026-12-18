package edu.course.lab08;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class TaskRecordCounter {

    private static final String HEADER =
            "id;title;category;estimatedHours;status";

    public int count(Path path)
            throws IOException, InterruptedException {

        int count = 0;

        try (BufferedReader reader = Files.newBufferedReader(
                path, StandardCharsets.UTF_8)) {

            String header = reader.readLine();

            if (!HEADER.equals(header)) {
                throw new IOException("Invalid header: " + path);
            }

            String line;

            while ((line = reader.readLine()) != null) {

                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedException();
                }

                if (valid(line)) {
                    count++;
                }
            }
        }

        return count;
    }

    private boolean valid(String line) {

        String[] fields = line.split(";", -1);

        if (fields.length != 5) {
            return false;
        }

        for (String field : fields) {
            if (field.isBlank() || field.contains("\"")) {
                return false;
            }
        }

        try {
            int hours = Integer.parseInt(fields[3].strip());

            if (hours < 0) {
                return false;
            }

        } catch (NumberFormatException ex) {
            return false;
        }

        String status = fields[4].strip();

        return status.equals("TODO")
                || status.equals("IN_PROGRESS")
                || status.equals("READY")
                || status.equals("DONE");
    }
}