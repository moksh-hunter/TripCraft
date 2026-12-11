package com.tripcraft.reporting;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

final class ReportPdf {
    private static final float MARGIN = 46;
    private static final float WIDTH = PDRectangle.A4.getWidth() - 2 * MARGIN;
    private final PDDocument document;
    private final PDType0Font font;
    private final List<PDPage> pages = new ArrayList<>();
    private PDPageContentStream content;
    private String section;
    private float y;

    private ReportPdf(PDDocument document, PDType0Font font) {
        this.document = document;
        this.font = font;
    }

    static byte[] render(String title, TravelReports.Report report) throws IOException {
        try (var document = new PDDocument();
             var fontFile = ReportPdf.class.getResourceAsStream("/report-fonts/NotoSans-Regular.ttf");
             var output = new ByteArrayOutputStream()) {
            if (fontFile == null) throw new IOException("Packaged report font unavailable");
            document.getDocumentInformation().setTitle("TripCraft · " + title);
            document.getDocumentCatalog().setLanguage("en");
            var pdf = new ReportPdf(document, PDType0Font.load(document, fontFile));
            try {
                pdf.add(title, report);
            } finally {
                if (pdf.content != null) pdf.content.close();
            }
            pdf.numberPages();
            document.save(output);
            return output.toByteArray();
        }
    }

    private void add(String title, TravelReports.Report report) throws IOException {
        page();
        text(title, 26);
        text(report.trip().name(), 19);
        text(report.trip().destination() + " · " + report.dates(), 11);
        text("TripCraft records at " + report.generated(), 9);
        text("Up to 150 rows per record section. Settlement history includes the latest 20 records.", 9);
        if (!report.trip().notes().isBlank()) text(report.trip().notes(), 10);
        entries("Itinerary · local activity times", report.activities());
        entries("Accommodation · local dates and times", report.stays());
        entries("Transportation · local endpoint times", report.journeys());
        if (report.budget() != null) {
            heading("Budget · " + report.currency());
            var totals = report.budget().totals();
            text("Budget " + money(report, totals.budget()) + "   Estimated " + money(report, totals.estimated())
                    + "   Actual " + money(report, totals.actual()), 11);
            text("Actual remaining " + money(report, totals.remaining()) + "   Planned headroom "
                    + money(report, totals.headroom()) + "   Emergency reserve " + money(report, report.reserve()), 11);
            for (var entry : report.budget().categories().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).toList()) {
                text(entry.getKey().name() + " · estimated " + money(report, entry.getValue().estimate())
                        + " · actual " + money(report, entry.getValue().actual()), 10);
            }
        }
        if (!report.expenses().isEmpty()) {
            heading("Expense ledger · date / title / category / amount");
            for (var expense : report.expenses()) {
                text(expense.date() + " · " + expense.title() + " · " + expense.category() + " · "
                        + money(report, expense.amount()) + " · " + expense.kind(), 10);
            }
        }
        if (report.settlements() != null) {
            heading("Group balances · paid / share / outstanding net");
            text("Shared expenses: " + money(report, report.settlements().groupTotal()), 11);
            for (var member : report.settlements().balances()) {
                text(member.name() + " · " + money(report, member.paid()) + " / " + money(report, member.share())
                        + " / " + money(report, member.net()), 10);
            }
            heading("Reimbursement history · latest records (UTC)");
            for (var payment : report.settlements().history()) {
                text(payment.time() + " · " + payment.payerName() + " → " + payment.recipientName()
                        + " · " + money(report, payment.amount()) + (payment.reversed() ? " · reversed" : ""), 10);
            }
            if (report.settlements().history().isEmpty()) text("No reimbursements recorded.", 10);
        }
        if (report.readiness() != null) {
            heading("Readiness from saved records");
            var readiness = report.readiness();
            text((readiness.readiness() == null ? "Insufficient evidence" : readiness.readiness() + "% ready")
                    + " · " + readiness.coverage() + "% evidence coverage. No live forecast used.", 11);
        }
    }

    private void entries(String label, List<TravelReports.Entry> records) throws IOException {
        if (records.isEmpty()) return;
        heading(label);
        for (var entry : records) {
            text(entry.when() + " · " + entry.title(), 11);
            text(entry.detail(), 10);
            if (!entry.booking().isBlank()) text("Booking reference " + entry.booking(), 10);
            if (!entry.notes().isBlank()) text(entry.notes(), 10);
        }
    }

    private void heading(String title) throws IOException {
        section = title;
        if (y < 100) {
            page();
        } else {
            y -= 13;
            line(section, 13);
        }
    }

    private void page() throws IOException {
        if (content != null) content.close();
        var page = new PDPage(PDRectangle.A4);
        document.addPage(page);
        pages.add(page);
        content = new PDPageContentStream(document, page);
        y = PDRectangle.A4.getHeight() - MARGIN;
        line("TRIPCRAFT  /  TRAVEL REPORTS", 10);
        y -= 15;
        if (section != null) line(section, 13);
    }

    private void text(String value, int size) throws IOException {
        var line = new StringBuilder();
        float length = 0;
        for (int character : value.codePoints().toArray()) {
            if (character == '\r') continue;
            if (character == '\n') {
                writeWrapped(line.toString().stripTrailing(), size);
                line.setLength(0);
                length = 0;
                continue;
            }
            String glyph = Character.isISOControl(character) ? " " : Character.toString(character);
            float glyphWidth;
            try {
                glyphWidth = font.getStringWidth(glyph) * size / 1000;
            } catch (IllegalArgumentException unsupported) {
                glyph = "?";
                glyphWidth = font.getStringWidth(glyph) * size / 1000;
            }
            if (length + glyphWidth > WIDTH) {
                int lastSpace = line.lastIndexOf(" ");
                if (lastSpace > 0) {
                    writeWrapped(line.substring(0, lastSpace), size);
                    line.delete(0, lastSpace + 1);
                    length = font.getStringWidth(line.toString()) * size / 1000;
                } else {
                    writeWrapped(line.toString(), size);
                    line.setLength(0);
                    length = 0;
                }
            }
            line.append(glyph);
            length += glyphWidth;
        }
        if (!line.isEmpty()) writeWrapped(line.toString().stripTrailing(), size);
    }

    private void writeWrapped(String value, int size) throws IOException {
        if (y < 65) page();
        line(value, size);
    }

    private void line(String value, int size) throws IOException {
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(MARGIN, y);
        content.showText(value);
        content.endText();
        y -= size + 6;
    }

    private void numberPages() throws IOException {
        for (int i = 0; i < pages.size(); i++) {
            try (var footer = new PDPageContentStream(document, pages.get(i), PDPageContentStream.AppendMode.APPEND, true, true)) {
                footer.beginText();
                footer.setFont(font, 9);
                footer.newLineAtOffset(MARGIN, 35);
                footer.showText("TripCraft   ·   " + (i + 1) + " / " + pages.size());
                footer.endText();
            }
        }
    }

    private String money(TravelReports.Report report, BigDecimal amount) {
        return ("INR".equals(report.currency()) ? "₹" : "$") + amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }
}
