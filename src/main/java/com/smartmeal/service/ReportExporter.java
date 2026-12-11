package com.smartmeal.service;

import com.smartmeal.interfaces.Reportable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Writes any {@link Reportable} to a plain text file.
 *
 * <p>
 * SYLLABUS ----- Interfaces in action: the exporter does not know whether it
 * is exporting a {@code MonthlyReport} or a future {@code MemberReport}; it
 * only
 * knows the {@link Reportable} contract.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Exception handling: {@code IOException} is converted to an
 * {@code UncheckedIOException} so the UI code does not have to declare
 * {@code throws} everywhere, but the original cause is preserved.
 * </p>
 */
public final class ReportExporter {

    private ReportExporter() {
    }

    public static Path export(Reportable reportable, Path directory) {
        try {
            Files.createDirectories(directory);
            Path file = directory.resolve(reportable.getSuggestedFileName());
            Files.writeString(file, reportable.generateReport(), StandardCharsets.UTF_8);
            return file;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write report file", e);
        }
    }

    /** Writes several reports into one folder. */
    public static List<Path> exportAll(List<? extends Reportable> reports, Path directory) {
        return reports.stream().map(r -> export(r, directory)).toList();
    }

    /** CSV export of transaction lines - handy for Excel. */
    public static Path exportTransactionsCsv(List<String[]> rows, Path file) {
        try {
            Files.createDirectories(file.getParent());
            StringBuilder sb = new StringBuilder("date,type,description,amount\n");
            for (String[] row : rows) {
                sb.append(String.join(",", row)).append('\n');
            }
            Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
            return file;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write CSV file", e);
        }
    }
}
