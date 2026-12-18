package ar.gestorpenal.aiassist;

import ar.gestorpenal.casefile.CaseKnowledge;
import ar.gestorpenal.deadline.DeadlineKnowledge;
import ar.gestorpenal.hearing.HearingKnowledge;
import ar.gestorpenal.knowledge.KnowledgeItem;
import ar.gestorpenal.knowledge.KnowledgeText;
import ar.gestorpenal.security.AuthenticatedUser;
import ar.gestorpenal.task.TaskKnowledge;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Chooses the records a question needs (ADR-0051), never the whole database: only what the user may
 * see, read through each feature's own permission checks, most relevant first, within the budget of
 * {@link ChatContext}.
 *
 * <ul>
 *   <li>About one case: the case, its hearings, coercive measures, deadlines and tasks.
 *   <li>About everything: the cases the question names (by caption or number) in full, then the
 *       agenda from a week ago to three weeks ahead, the deadlines that need attention, the pending
 *       tasks, and a short list of the latest cases.
 * </ul>
 */
@Component
class ChatRetrieval {

    static final int NAMED_CASES = 3;
    static final int CASE_HEARINGS = 40;
    static final int NAMED_CASE_HEARINGS = 8;
    static final int TASKS = 30;
    static final int DEADLINE_DAYS = 30;
    static final int CASE_INDEX = 40;
    static final int AGENDA_DAYS_BACK = 7;
    static final int AGENDA_DAYS_AHEAD = 23;
    private static final int MAX_SEARCH_WORDS = 6;

    /** Words too common to find a case by. */
    private static final Set<String> STOPWORDS = Set.of(
            "audiencia", "audiencias", "causa", "causas", "cuál", "cual", "cuáles", "cuales", "cuándo", "cuando",
            "cuánto", "cuanto", "cuántas", "cuantas", "cuántos", "cuantos", "dónde", "donde", "desde", "hasta",
            "entre", "esta", "este", "estas", "estos", "semana", "próxima", "proxima", "próximo", "proximo",
            "tengo", "tenemos", "tiene", "tienen", "plazo", "plazos", "tarea", "tareas", "sobre", "para",
            "porque", "quién", "quien", "qué", "como", "cómo", "hacer", "hago", "todas", "todos", "todo",
            "algo", "alguna", "alguno", "resumen", "resumí", "resumime", "decime", "contame", "mostrame",
            "imputado", "imputados", "imputada", "detenido", "detenidos", "vence", "vencen", "vencidos",
            "mañana", "ayer", "pasado", "fecha", "hora", "juez", "jueza", "sala", "estado", "etapa", "medida",
            "medidas", "preparar", "prepará", "necesito", "quiero", "podés", "podes", "puedo", "favor", "gracias",
            "hola", "también", "tambien", "pendiente", "pendientes", "cliente", "clientes", "legajo", "número",
            "numero", "estudio", "abogado", "abogada", "ellos", "ellas", "otra", "otro", "más", "menos", "mucho");

    private final CaseKnowledge caseKnowledge;
    private final HearingKnowledge hearingKnowledge;
    private final DeadlineKnowledge deadlineKnowledge;
    private final TaskKnowledge taskKnowledge;
    private final Clock clock;

    ChatRetrieval(
            CaseKnowledge caseKnowledge,
            HearingKnowledge hearingKnowledge,
            DeadlineKnowledge deadlineKnowledge,
            TaskKnowledge taskKnowledge,
            Clock clock) {
        this.caseKnowledge = caseKnowledge;
        this.hearingKnowledge = hearingKnowledge;
        this.deadlineKnowledge = deadlineKnowledge;
        this.taskKnowledge = taskKnowledge;
        this.clock = clock;
    }

    /** The records of one case, or empty when the user cannot see it. */
    Optional<ChatContext> forCase(AuthenticatedUser user, UUID caseId) {
        Optional<KnowledgeItem> caseFile = caseKnowledge.caseFile(user, caseId);
        if (caseFile.isEmpty()) {
            return Optional.empty();
        }
        ChatContext context = new ChatContext();
        context.add(caseFile.get());
        context.addAll(deadlineKnowledge.ofCase(user, caseId));
        context.addAll(hearingKnowledge.measuresOfCase(user, caseId, caseFile.get().caseCaption()));
        context.addAll(hearingKnowledge.ofCase(user, caseId, CASE_HEARINGS));
        context.addAll(taskKnowledge.ofCase(user, caseId, TASKS));
        return Optional.of(context);
    }

    /** The records for a question about everything the user can see. */
    ChatContext forEverything(AuthenticatedUser user, String question) {
        ChatContext context = new ChatContext();
        for (UUID caseId : namedCases(user, question)) {
            caseKnowledge.caseFile(user, caseId).ifPresent(context::add);
            context.addAll(deadlineKnowledge.ofCase(user, caseId));
            context.addAll(hearingKnowledge.ofCase(user, caseId, NAMED_CASE_HEARINGS));
        }
        LocalDate today = LocalDate.now(clock.withZone(KnowledgeText.ZONE));
        context.addAll(hearingKnowledge.agenda(user, today.minusDays(AGENDA_DAYS_BACK), today.plusDays(AGENDA_DAYS_AHEAD)));
        context.addAll(deadlineKnowledge.needingAttention(user, DEADLINE_DAYS));
        context.addAll(taskKnowledge.pending(user, TASKS));
        context.addAll(caseKnowledge.cases(user, "", CASE_INDEX));
        return context;
    }

    /** The cases whose caption or number contains a meaningful word of the question, at most {@value #NAMED_CASES}. */
    private List<UUID> namedCases(AuthenticatedUser user, String question) {
        Set<UUID> found = new LinkedHashSet<>();
        for (String word : searchWords(question)) {
            for (KnowledgeItem item : caseKnowledge.cases(user, word, NAMED_CASES)) {
                found.add(item.id());
            }
            if (found.size() >= NAMED_CASES) {
                break;
            }
        }
        return new ArrayList<>(found).subList(0, Math.min(found.size(), NAMED_CASES));
    }

    /** Words of four or more letters or digits that are not common words, in order, at most six. */
    static List<String> searchWords(String question) {
        Set<String> words = new LinkedHashSet<>();
        for (String token : question.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (token.length() >= 4 && !STOPWORDS.contains(token)) {
                words.add(token);
            }
            if (words.size() == MAX_SEARCH_WORDS) {
                break;
            }
        }
        return List.copyOf(words);
    }
}
