package ar.gestorpenal.aiassist;

import ar.gestorpenal.knowledge.KnowledgeItem;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the model's labels ({@code [F3]}, {@code [F1, F4]}) into numbered citations ({@code [1]},
 * {@code [2]}) of the records that were really sent. A label the model invented is dropped, so every
 * citation on screen links to a record the user can open (ADR-0051).
 */
final class ChatAnswers {

    private static final Pattern LABELS = Pattern.compile("\\[\\s*(F\\d+(?:\\s*[,;]\\s*F\\d+)*)\\s*\\]");
    private static final Pattern LABEL = Pattern.compile("F(\\d+)");

    /** A numbered citation of an earlier answer, removed before the answer goes back as history. */
    private static final Pattern CITATION = Pattern.compile("\\s?\\[\\d+\\]");

    private ChatAnswers() {}

    record Cited(String text, List<KnowledgeItem> sources) {}

    static Cited cite(String answer, ChatContext context) {
        Map<KnowledgeItem, Integer> numbers = new LinkedHashMap<>();
        Matcher matcher = LABELS.matcher(answer);
        StringBuilder text = new StringBuilder();
        int last = 0;
        while (matcher.find()) {
            text.append(answer, last, matcher.start());
            last = matcher.end();
            StringBuilder citations = new StringBuilder();
            Matcher label = LABEL.matcher(matcher.group(1));
            while (label.find()) {
                KnowledgeItem item = context.byLabel(parse(label.group(1)));
                if (item != null) {
                    String citation = "[" + numbers.computeIfAbsent(item, ignored -> numbers.size() + 1) + "]";
                    if (citations.indexOf(citation) < 0) {
                        citations.append(citation);
                    }
                }
            }
            if (citations.isEmpty()) {
                trimTrailingSpaces(text);
            } else {
                text.append(citations);
            }
        }
        text.append(answer, last, answer.length());
        return new Cited(text.toString().strip(), new ArrayList<>(numbers.keySet()));
    }

    private static void trimTrailingSpaces(StringBuilder text) {
        while (!text.isEmpty() && text.charAt(text.length() - 1) == ' ') {
            text.setLength(text.length() - 1);
        }
    }

    /** An earlier answer without its citations: their numbers belong to records of another question. */
    static String withoutCitations(String answer) {
        return CITATION.matcher(answer).replaceAll("");
    }

    private static int parse(String digits) {
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException tooLong) {
            return -1;
        }
    }
}
