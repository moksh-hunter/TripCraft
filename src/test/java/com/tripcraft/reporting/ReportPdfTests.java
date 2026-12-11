package com.tripcraft.reporting;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripcraft.budget.BudgetLedger;
import com.tripcraft.budget.BudgetTotals;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

class ReportPdfTests {
    @Test
    void reportKeepsCurrencyAndLastRowAcrossRepeatedPageHeadings() throws Exception {
        var totals = new BudgetTotals(new BigDecimal("3000.00"), new BigDecimal("2930.25"), new BigDecimal("1234.56"));
        var ledger = new BudgetLedger.Summary(totals, Map.of(BudgetLedger.Category.FOOD,
                new BudgetLedger.Line(new BigDecimal("2930.25"), new BigDecimal("1234.56"), BigDecimal.ZERO)));
        var rows = IntStream.rangeClosed(1, 120).mapToObj(index -> new TravelReports.Expense(
                LocalDate.of(2027, 2, 12), "Reference" + index + " WideTitle".repeat(9), "FOOD",
                new BigDecimal("12.01"), "ACTUAL")).toList();
        var report = new TravelReports.Report(new TravelReports.Info("Jaipur & Tokyo", "Jaipur", ""), "Saved dates",
                "INR", new BigDecimal("50.00"), Instant.parse("2026-12-11T00:00:00Z"),
                List.of(), List.of(), List.of(), ledger, rows, null, null);
        try (var pdf = Loader.loadPDF(ReportPdf.render("Trip budget", report))) {
            assertThat(pdf.getNumberOfPages()).isGreaterThan(2);
            assertThat(pdf.getDocumentCatalog().getLanguage()).isEqualTo("en");
            var stripper = new PDFTextStripper();
            assertThat(stripper.getText(pdf)).contains("Jaipur & Tokyo", "₹1234.56", "₹1765.44", "₹69.75",
                    "₹50.00", "2026-12-11T00:00:00Z", "Reference120", "₹12.01");
            int last = pdf.getNumberOfPages();
            stripper.setStartPage(last);
            stripper.setEndPage(last);
            assertThat(stripper.getText(pdf)).contains("Expense ledger", last + " / " + last);
        }
    }
}
