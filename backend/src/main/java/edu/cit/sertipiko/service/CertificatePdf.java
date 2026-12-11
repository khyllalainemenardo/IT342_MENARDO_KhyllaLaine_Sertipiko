package edu.cit.sertipiko.service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Image;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfGState;
import com.lowagie.text.pdf.PdfWriter;
import edu.cit.sertipiko.entity.CertificateTemplate;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.Instant;

/** Draws the participant's name (and optional details and verification footer) onto the uploaded template. */
public final class CertificatePdf {

    private CertificatePdf() {
    }

    public static byte[] render(CertificateTemplate t, String name, String title, Instant date,
                                String code, String verifyUrl) {
        try {
            float pageW = t.getImageWidth() >= t.getImageHeight() ? 842f : 595f;
            float scale = pageW / t.getImageWidth();
            float pageH = t.getImageHeight() * scale;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document doc = new Document(new Rectangle(pageW, pageH), 0, 0, 0, 0);
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            doc.open();
            Image img = Image.getInstance(t.getImageData());
            img.scaleAbsolute(pageW, pageH);
            img.setAbsolutePosition(0, 0);
            doc.add(img);

            PdfContentByte cb = writer.getDirectContent();
            BaseFont small = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, false);
            Color color = Color.decode(t.getTextColor());

            // ISS-03: Unicode fonts with per-character fallback, so names outside
            // Western European letters are drawn instead of silently dropped.
            float size = t.getFontSize() * scale;
            Phrase nameLine = CertificateFonts.bold(name, size, color);
            float textW = ColumnText.getWidth(nameLine);
            if (textW > pageW * 0.9f) {
                size *= pageW * 0.9f / textW; // shrink long names to fit
                nameLine = CertificateFonts.bold(name, size, color);
            }
            float x = t.getNameX() * scale;
            float y = pageH - t.getNameY() * scale - 0.35f * size;
            ColumnText.showTextAligned(cb, Element.ALIGN_CENTER, nameLine, x, y, 0);
            if (t.isShowDetails()) {
                float detail = Math.max(7f, size * 0.38f);
                Phrase details = CertificateFonts.regular(
                        "for attending \"" + title + "\" on " + TimeFormat.date(date), detail, color);
                ColumnText.showTextAligned(cb, Element.ALIGN_CENTER, details, x, y - size * 0.9f, 0);
            }

            String footer = "Certificate code " + VerificationCodes.format(code) + "  |  Verify at " + verifyUrl;
            float fw = small.getWidthPoint(footer, 7f);
            cb.saveState();
            PdfGState gs = new PdfGState();
            gs.setFillOpacity(0.75f);
            cb.setGState(gs);
            cb.setColorFill(Color.WHITE);
            cb.rectangle((pageW - fw) / 2 - 6, 4, fw + 12, 14);
            cb.fill();
            cb.restoreState();
            cb.beginText();
            cb.setColorFill(Color.DARK_GRAY);
            cb.setFontAndSize(small, 7f);
            cb.showTextAligned(Element.ALIGN_CENTER, footer, pageW / 2, 8, 0);
            cb.endText();

            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Could not generate the certificate PDF: " + e.getMessage(), e);
        }
    }
}
