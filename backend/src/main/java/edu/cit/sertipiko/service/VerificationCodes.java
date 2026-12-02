package edu.cit.sertipiko.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Locale;

/**
 * Certificate verification codes: 16 random Crockford base32 characters (80 bits), shown as
 * XXXX-XXXX-XXXX-XXXX. The alphabet has no I, L, O, or U, so codes are easy to read and type.
 */
@Component
public class VerificationCodes {

    static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    public static final int LENGTH = 16;

    private final SecureRandom random = new SecureRandom();

    public String newCode() {
        StringBuilder sb = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    /** Accepts lower case, spaces, dashes, and the usual look-alikes; returns null if it cannot be a code. */
    public static String normalize(String input) {
        if (input == null) {
            return null;
        }
        String s = input.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "")
                .replace('O', '0').replace('I', '1').replace('L', '1');
        if (s.length() != LENGTH) {
            return null;
        }
        for (int i = 0; i < s.length(); i++) {
            if (ALPHABET.indexOf(s.charAt(i)) < 0) {
                return null;
            }
        }
        return s;
    }

    public static String format(String code) {
        if (code == null || code.length() != LENGTH) {
            return code;
        }
        return code.substring(0, 4) + "-" + code.substring(4, 8) + "-" + code.substring(8, 12) + "-" + code.substring(12);
    }
}
