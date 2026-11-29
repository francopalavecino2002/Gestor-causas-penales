package ar.gestorpenal.deadline;

import ar.gestorpenal.knowledge.KnowledgeItem;
import ar.gestorpenal.knowledge.KnowledgeItem.Kind;
import ar.gestorpenal.knowledge.KnowledgeText;
import ar.gestorpenal.security.AuthenticatedUser;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Deadlines written as text for the AI assistant's chat (ADR-0051). Every item keeps the rule's legal
 * source and the disclaimer (CLAUDE.md, rule 6), so the assistant can repeat them.
 */
@Service
public class DeadlineKnowledge {

    private final DeadlineService service;

    DeadlineKnowledge(DeadlineService service) {
        this.service = service;
    }

    /** The case's deadlines that are not archived. */
    public List<KnowledgeItem> ofCase(AuthenticatedUser user, UUID caseId) {
        try {
            return service.listByCase(user, caseId, false).stream().map(DeadlineKnowledge::item).toList();
        } catch (DeadlineNotFoundException notVisible) {
            return List.of();
        }
    }

    /** What the Plazos screen shows: overdue, due within {@code withinDays} or not calculable. */
    public List<KnowledgeItem> needingAttention(AuthenticatedUser user, int withinDays) {
        return service.upcoming(user, withinDays).stream().map(DeadlineKnowledge::item).toList();
    }

    private static KnowledgeItem item(DeadlineView deadline) {
        DeadlineView.RuleRef rule = deadline.rule();
        KnowledgeText text = KnowledgeText.lines()
                .add("Plazo", rule.name())
                .add("Causa", deadline.caseCaption())
                .add("Imputado", deadline.defendantName())
                .add("Fuente legal", rule.source())
                .add("Consecuencia", rule.consequence())
                .add("Estado de la jurisprudencia", rule.caseLawStatus())
                .add("Desde", KnowledgeText.day(deadline.triggeredOn()))
                .add("Vence", deadline.dueAt() == null ? KnowledgeText.day(deadline.dueOn()) : KnowledgeText.dayAndTime(deadline.dueAt()))
                .add("Situación", status(deadline.status()))
                .add("Días que faltan", deadline.daysLeft())
                .add("Días suspendido", deadline.suspendedDays() > 0 ? deadline.suspendedDays() : null)
                .add("Prórrogas", deadline.extensions().isEmpty() ? null : deadline.extensions().size())
                .add("Cumplido el", KnowledgeText.day(deadline.metOn()))
                .add("Notas", deadline.notes())
                .add("Aviso", deadline.disclaimer());
        if (rule.detainee()) {
            text.line("Plazo de imputado detenido");
        }
        String due = deadline.dueOn() == null ? "sin fecha calculada" : "vence " + KnowledgeText.day(deadline.dueOn());
        return new KnowledgeItem(Kind.DEADLINE, deadline.id(), deadline.caseId(), deadline.caseCaption(),
                rule.name() + " · " + due, text.build());
    }

    private static String status(DeadlineStatus status) {
        return switch (status) {
            case MET -> "cumplido";
            case SUSPENDED -> "suspendido";
            case NOT_CALCULABLE -> "no se puede calcular: falta el calendario judicial, contalo a mano";
            case OVERDUE -> "vencido";
            case DUE_SOON -> "vence pronto";
            case RUNNING -> "corriendo";
        };
    }
}
