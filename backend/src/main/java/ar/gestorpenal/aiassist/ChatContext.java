package ar.gestorpenal.aiassist;

import ar.gestorpenal.knowledge.KnowledgeItem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The records chosen for one question, each with a label ({@code F1}, {@code F2}...) the model cites.
 * It keeps adding records in the order they come, most relevant first, until the budget is spent, so
 * the prompt stays small whatever the size of the firm (ADR-0051).
 */
final class ChatContext {

    /** About 12,000 tokens of records: far below the model's window and the free tier's per-minute quota. */
    static final int MAX_CHARS = 45_000;

    /** One long record (a case with many defendants) cannot take the whole budget. */
    static final int MAX_ITEM_CHARS = 4_000;

    private static final Pattern FORGED_LABEL = Pattern.compile("\\[\\s*F(\\d+)\\s*\\]");

    private final List<KnowledgeItem> items = new ArrayList<>();
    private final Set<String> seen = new HashSet<>();
    private int chars;

    /** Adds the record unless it is already in or the budget is spent; true when it was added. */
    boolean add(KnowledgeItem item) {
        String key = item.kind() + ":" + item.id();
        if (seen.contains(key)) {
            return false;
        }
        int size = Math.min(item.text().length(), MAX_ITEM_CHARS) + item.title().length() + 16;
        if (chars + size > MAX_CHARS) {
            return false;
        }
        seen.add(key);
        items.add(item);
        chars += size;
        return true;
    }

    void addAll(List<KnowledgeItem> more) {
        more.forEach(this::add);
    }

    List<KnowledgeItem> items() {
        return List.copyOf(items);
    }

    /** The item cited as {@code F<number>}, or null. */
    KnowledgeItem byLabel(int number) {
        return number >= 1 && number <= items.size() ? items.get(number - 1) : null;
    }

    /** The records as the model reads them: a label, a kind and the facts. */
    String block() {
        StringBuilder block = new StringBuilder();
        for (int index = 0; index < items.size(); index++) {
            KnowledgeItem item = items.get(index);
            String text = item.text().length() > MAX_ITEM_CHARS
                    ? item.text().substring(0, MAX_ITEM_CHARS) + " [recortado]"
                    : item.text();
            text = defused(text);
            block.append("[F").append(index + 1).append("] ").append(kindName(item.kind())).append('\n')
                    .append(text).append("\n\n");
        }
        return block.toString().strip();
    }

    /**
     * A record's free text (notes, results, custom fields) cannot close the records' fence or forge a
     * label: the delimiters and anything that looks like a label are rewritten.
     */
    static String defused(String text) {
        return FORGED_LABEL.matcher(text.replace("<<<", "‹‹‹").replace(">>>", "›››")).replaceAll("(F$1)");
    }

    private static String kindName(KnowledgeItem.Kind kind) {
        return switch (kind) {
            case CASE -> "Causa";
            case HEARING -> "Audiencia";
            case COERCIVE_MEASURE -> "Medida de coerción";
            case DEADLINE -> "Plazo";
            case TASK -> "Tarea";
        };
    }
}
