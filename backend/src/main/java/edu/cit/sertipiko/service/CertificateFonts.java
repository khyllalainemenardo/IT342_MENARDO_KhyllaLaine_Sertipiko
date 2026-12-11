package edu.cit.sertipiko.service;

import com.lowagie.text.Font;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.FontSelector;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Fonts for certificate text (ISS-03). Liberation Serif (embedded, metric-compatible with Times)
 * covers Latin, Latin Extended, Greek, and Cyrillic; the standard Adobe CJK fonts cover Chinese,
 * Japanese, and Korean. Each character is drawn with the first font that has it.
 */
public final class CertificateFonts {

    private static final List<BaseFont> BOLD;
    private static final List<BaseFont> REGULAR;

    static {
        try {
            List<BaseFont> cjk = List.of(
                    BaseFont.createFont("STSong-Light", "UniGB-UCS2-H", BaseFont.NOT_EMBEDDED),
                    BaseFont.createFont("MSung-Light", "UniCNS-UCS2-H", BaseFont.NOT_EMBEDDED),
                    BaseFont.createFont("KozMinPro-Regular", "UniJIS-UCS2-H", BaseFont.NOT_EMBEDDED),
                    BaseFont.createFont("HYSMyeongJo-Medium", "UniKS-UCS2-H", BaseFont.NOT_EMBEDDED));
            BOLD = concat(load("liberation/LiberationSerif-Bold.ttf"), cjk);
            REGULAR = concat(load("liberation/LiberationSerif-Regular.ttf"), cjk);
        } catch (Exception e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private CertificateFonts() {
    }

    /** The name line: bold serif. */
    public static Phrase bold(String text, float size, Color color) {
        return phrase(BOLD, text, size, color);
    }

    /** The seminar title and date line: regular serif. */
    public static Phrase regular(String text, float size, Color color) {
        return phrase(REGULAR, text, size, color);
    }

    /** True when every character of {@code text} can be drawn on a certificate. */
    public static boolean canRender(String text) {
        return unsupported(text).isEmpty();
    }

    /** The characters of {@code text} that no certificate font can draw. */
    public static Set<String> unsupported(String text) {
        Set<String> missing = new LinkedHashSet<>();
        if (text == null) {
            return missing;
        }
        text.codePoints().forEach(cp -> {
            if (Character.isWhitespace(cp)) {
                return;
            }
            boolean found = false;
            for (BaseFont f : REGULAR) {
                if (cp <= 0xFFFF && f.charExists(cp)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                missing.add(new String(Character.toChars(cp)));
            }
        });
        return missing;
    }

    private static Phrase phrase(List<BaseFont> fonts, String text, float size, Color color) {
        FontSelector selector = new FontSelector();
        for (BaseFont f : fonts) {
            selector.addFont(new Font(f, size, Font.NORMAL, color));
        }
        return selector.process(text);
    }

    private static BaseFont load(String resource) throws IOException {
        try (InputStream in = BaseFont.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("Font not found on the classpath: " + resource);
            }
            byte[] bytes = in.readAllBytes();
            return BaseFont.createFont(resource, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, bytes, null);
        }
    }

    private static List<BaseFont> concat(BaseFont first, List<BaseFont> rest) {
        List<BaseFont> all = new java.util.ArrayList<>();
        all.add(first);
        all.addAll(rest);
        return List.copyOf(all);
    }
}
