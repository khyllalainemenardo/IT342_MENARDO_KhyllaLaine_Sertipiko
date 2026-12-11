package edu.cit.sertipiko.service;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import edu.cit.sertipiko.entity.CertificateTemplate;
import edu.cit.sertipiko.entity.Seminar;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/** ISS-03: names outside Western European letters must be drawn on the certificate. */
public class CertificatePdfTest {

    @Test
    void render_unicodeNames_drawsEveryCharacter() throws Exception {
        CertificateTemplate t = template();
        for (String name : new String[]{"José Peñaflorida", "Nguyễn Văn Đức", "Дмитрий Иванов", "王小明", "김민준"}) {
            byte[] pdf = CertificatePdf.render(t, name, "Data Privacy Workshop", Instant.parse("2026-12-10T01:00:00Z"),
                    "ABCD2345EFGH6789", "http://localhost:5173/verify/ABCD");
            assertThat(pdf).isNotEmpty();
            if (!name.matches(".*\\p{IsHan}.*|.*\\p{IsHangul}.*")) {
                // Embedded Liberation Serif text can be extracted back exactly.
                String text = new PdfTextExtractor(new PdfReader(pdf)).getTextFromPage(1);
                assertThat(text.replace(" ", "")).contains(name.replace(" ", ""));
            }
        }
    }

    @Test
    void canRender_acceptsSupportedScripts_rejectsUnsupported() {
        assertThat(CertificateFonts.canRender("María Clara O'Neil-Santos")).isTrue();
        assertThat(CertificateFonts.canRender("王小明")).isTrue();
        assertThat(CertificateFonts.canRender("김민준")).isTrue();
        assertThat(CertificateFonts.unsupported("Ali สม")).containsExactly("ส", "ม");
        assertThat(CertificateFonts.canRender("علي")).isFalse();
        assertThatCode(() -> CertificateFonts.unsupported(null)).doesNotThrowAnyException();
    }

    public static CertificateTemplate template() throws Exception {
        BufferedImage img = new BufferedImage(1200, 800, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(img, "png", png);
        CertificateTemplate t = new CertificateTemplate(new Seminar());
        t.replaceImage(png.toByteArray(), "image/png", 1200, 800, Instant.now());
        return t;
    }
}
