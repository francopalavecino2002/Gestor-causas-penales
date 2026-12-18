package ar.gestorpenal.knowledge;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/** Builds the lines of a {@link KnowledgeItem}: "Etiqueta: valor", skipping empty values. */
public final class KnowledgeText {

    /** The firm's local time, as every screen shows it (UTC-3 all year). */
    public static final ZoneId ZONE = ZoneId.of("America/Argentina/Salta");

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DAY_AND_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final List<String> lines = new ArrayList<>();

    public static KnowledgeText lines() {
        return new KnowledgeText();
    }

    /** Adds "label: value" unless the value is null or blank. */
    public KnowledgeText add(String label, Object value) {
        if (value == null) {
            return this;
        }
        String text = value.toString().strip();
        if (!text.isEmpty()) {
            lines.add(label + ": " + text);
        }
        return this;
    }

    /** Adds a line as it is, unless it is blank. */
    public KnowledgeText line(String text) {
        if (text != null && !text.isBlank()) {
            lines.add(text.strip());
        }
        return this;
    }

    public String build() {
        StringJoiner joiner = new StringJoiner("\n");
        lines.forEach(joiner::add);
        return joiner.toString();
    }

    public static String day(LocalDate day) {
        return day == null ? null : DAY.format(day);
    }

    public static String dayAndTime(Instant instant) {
        return instant == null ? null : DAY_AND_TIME.format(instant.atZone(ZONE));
    }

    /** "Sí" or "No", as the screens say it. */
    public static String yesNo(boolean value) {
        return value ? "Sí" : "No";
    }
}
