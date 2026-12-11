package com.smartmeal.service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.smartmeal.dto.ReportResponse;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

/**
 * Renders the monthly report as a downloadable PDF (OpenPDF).
 *
 * <p>Money is written as "Tk" because the standard PDF fonts do not contain
 * the taka sign glyph; embedding a Bengali font for one symbol is not worth
 * the extra file size.</p>
 */
@Service
public class PdfReportService {

    private static final Color BRAND_GREEN = new Color(14, 107, 79);
    private static final Color LIGHT_GREY = new Color(240, 244, 242);
    private static final DateTimeFormatter GENERATED_AT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final ReportService reportService;

    public PdfReportService(ReportService reportService) {
        this.reportService = reportService;
    }

    /** Builds the PDF for one month ("2026-12", or null for the current month). */
    public byte[] monthlyReportPdf(String monthText, Long messOwnerId) {
        ReportResponse report = reportService.monthlyReport(monthText, messOwnerId);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(document, out);
            document.open();

            addLogo(document);

            Font appNameFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 24, BRAND_GREEN);
            Paragraph appName = new Paragraph("Meal Manager", appNameFont);
            appName.setAlignment(Element.ALIGN_CENTER);
            document.add(appName);

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15);
            Paragraph title = new Paragraph(
                    "Monthly Balance Sheet - " + monthName(report.month()) + " " + report.year(),
                    titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);

            Font muted = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY);
            Paragraph generated = new Paragraph(
                    "Generated at " + report.generatedAt().format(GENERATED_AT), muted);
            generated.setAlignment(Element.ALIGN_CENTER);
            document.add(generated);
            document.add(new Paragraph(" "));

            document.add(summaryTable(report));
            document.add(new Paragraph(" "));

            Font headingFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, BRAND_GREEN);
            document.add(new Paragraph("Member balances", headingFont));
            document.add(new Paragraph(" "));
            document.add(memberTable(report));

            document.add(new Paragraph(" "));
            document.add(new Paragraph(
                    "Due = meal cost - deposit. A negative due means the member has advance balance.",
                    muted));

            document.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Could not generate the PDF report", ex);
        }
    }

    private void addLogo(Document document) {
        try {
            byte[] logoBytes = new ClassPathResource("static/img/logo-full.png")
                    .getInputStream().readAllBytes();
            Image logo = Image.getInstance(logoBytes);
            logo.scaleToFit(200, 64);
            logo.setAlignment(Element.ALIGN_CENTER);
            document.add(logo);
            document.add(new Paragraph(" "));
        } catch (Exception ignored) {
            // The report is still valid without the logo image.
        }
    }

    private PdfPTable summaryTable(ReportResponse report) {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setWidths(new float[] { 55, 45 });

        summaryRow(table, "Total meals", String.valueOf(report.totalMeals()));
        summaryRow(table, "Meal rate", money(report.mealRate()));
        summaryRow(table, "Total deposit", money(report.totalDeposit()));
        summaryRow(table, "Total bazar", money(report.totalBazar()));
        summaryRow(table, "Other expenses", money(report.totalOtherExpense()));
        summaryRow(table, "Total expense", money(report.totalExpense()));
        summaryRow(table, "Mess balance (deposit - expense)", money(report.messBalance()));
        return table;
    }

    private void summaryRow(PdfPTable table, String label, String value) {
        Font labelFont = FontFactory.getFont(FontFactory.HELVETICA, 11);
        Font valueFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        labelCell.setBackgroundColor(LIGHT_GREY);
        labelCell.setPadding(6);
        PdfPCell valueCell = new PdfPCell(new Phrase(value, valueFont));
        valueCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        valueCell.setPadding(6);
        table.addCell(labelCell);
        table.addCell(valueCell);
    }

    private PdfPTable memberTable(ReportResponse report) {
        PdfPTable table = new PdfPTable(5);
        table.setWidthPercentage(100);
        table.setWidths(new float[] { 34, 12, 18, 18, 18 });
        table.setHeaderRows(1);

        for (String heading : new String[] { "Member", "Meals", "Deposit", "Meal cost", "Due" }) {
            Font font = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.WHITE);
            PdfPCell cell = new PdfPCell(new Phrase(heading, font));
            cell.setBackgroundColor(BRAND_GREEN);
            cell.setPadding(6);
            if (!heading.equals("Member")) {
                cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            }
            table.addCell(cell);
        }

        Font body = FontFactory.getFont(FontFactory.HELVETICA, 11);
        for (ReportResponse.MemberBalanceRow row : report.members()) {
            table.addCell(bodyCell(row.fullName(), body, false));
            table.addCell(bodyCell(String.valueOf(row.meals()), body, true));
            table.addCell(bodyCell(money(row.deposit()), body, true));
            table.addCell(bodyCell(money(row.mealCost()), body, true));
            table.addCell(bodyCell(money(row.due()), body, true));
        }
        return table;
    }

    private PdfPCell bodyCell(String text, Font font, boolean rightAlign) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(6);
        if (rightAlign) {
            cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        }
        return cell;
    }

    private String monthName(int month) {
        return java.time.Month.of(month)
                .getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH);
    }

    private String money(BigDecimal amount) {
        return "Tk " + String.format("%,.2f", amount);
    }
}
