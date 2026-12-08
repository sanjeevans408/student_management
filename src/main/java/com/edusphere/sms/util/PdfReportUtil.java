package com.edusphere.sms.util;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/**
 * PDF generator using OpenPDF for student report cards, fee receipts, and tabular reports.
 */
public final class PdfReportUtil {

    private static final Font TITLE_FONT = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(30, 41, 59));
    private static final Font SUBTITLE_FONT = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(100, 116, 139));
    private static final Font HEADER_FONT = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
    private static final Font BODY_FONT = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(15, 23, 42));
    private static final Color HEADER_BG = new Color(37, 99, 235);

    private PdfReportUtil() {
    }

    public static void writeTabularPdf(File file, String title, String subtitle,
                                       List<String> headers, List<List<String>> rows)
            throws IOException, DocumentException {
        Document document = new Document(PageSize.A4, 36, 36, 40, 36);
        try (FileOutputStream fos = new FileOutputStream(file)) {
            PdfWriter.getInstance(document, fos);
            document.open();

            Paragraph titlePara = new Paragraph(title, TITLE_FONT);
            titlePara.setSpacingAfter(4);
            document.add(titlePara);

            Paragraph subPara = new Paragraph(subtitle + "   |   Generated: " + LocalDate.now(), SUBTITLE_FONT);
            subPara.setSpacingAfter(14);
            document.add(subPara);

            PdfPTable table = new PdfPTable(headers.size());
            table.setWidthPercentage(100);
            table.setSpacingBefore(6);

            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, HEADER_FONT));
                cell.setBackgroundColor(HEADER_BG);
                cell.setPadding(7);
                cell.setHorizontalAlignment(Element.ALIGN_LEFT);
                table.addCell(cell);
            }

            for (List<String> row : rows) {
                for (String value : row) {
                    PdfPCell cell = new PdfPCell(new Phrase(value != null ? value : "", BODY_FONT));
                    cell.setPadding(6);
                    table.addCell(cell);
                }
            }

            document.add(table);
            document.close();
        }
    }
}
