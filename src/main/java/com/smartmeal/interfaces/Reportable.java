package com.smartmeal.interfaces;

/**
 * Contract for objects that can produce a downloadable/printed report.
 *
 * <p>
 * SYLLABUS ----- Interfaces (Final). Notice that {@code Reportable} and
 * {@link Payable} are independent contracts: {@code Member} implements both,
 * while {@code MonthlyReport} implements only {@code Reportable}. This
 * demonstrates interface-based, multiple-client abstraction.
 * </p>
 */
public interface Reportable {

    /** Short report title, e.g. "Monthly Report - December 2026". */
    String getReportTitle();

    /** The full report as plain text (used by the exporter and the UI). */
    String generateReport();

    /** File name suggestion for {@code FileReportExporter}. */
    String getSuggestedFileName();
}
