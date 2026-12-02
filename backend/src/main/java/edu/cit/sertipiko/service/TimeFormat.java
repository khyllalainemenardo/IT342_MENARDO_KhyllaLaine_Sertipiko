package edu.cit.sertipiko.service;

import edu.cit.sertipiko.config.AppProperties;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formats instants in the school's time zone (app.timezone) for emails, PDFs, and CSV exports. */
@Component
public class TimeFormat {

    private static volatile ZoneId zone = ZoneId.of("Asia/Manila");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("MMMM d, yyyy h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);

    public TimeFormat(AppProperties props) {
        zone = props.zone();
    }

    public static ZoneId zone() {
        return zone;
    }

    public static String format(Instant t) {
        return t == null ? "" : DATE_TIME.format(t.atZone(zone));
    }

    public static String date(Instant t) {
        return t == null ? "" : DATE.format(t.atZone(zone));
    }
}
