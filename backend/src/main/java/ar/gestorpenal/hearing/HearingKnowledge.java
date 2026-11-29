package ar.gestorpenal.hearing;

import ar.gestorpenal.casefile.Cases;
import ar.gestorpenal.casefile.DefendantRef;
import ar.gestorpenal.knowledge.KnowledgeItem;
import ar.gestorpenal.knowledge.KnowledgeItem.Kind;
import ar.gestorpenal.knowledge.KnowledgeText;
import ar.gestorpenal.security.AuthenticatedUser;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Hearings and coercive measures written as text for the AI assistant's chat (ADR-0051). It goes
 * through the same services as the agenda and the case screen, so reserved cases the user cannot see
 * are never included.
 */
@Service
public class HearingKnowledge {

    private final HearingService hearings;
    private final AgendaService agenda;
    private final CoerciveMeasureService measures;
    private final Cases cases;

    HearingKnowledge(HearingService hearings, AgendaService agenda, CoerciveMeasureService measures, Cases cases) {
        this.hearings = hearings;
        this.agenda = agenda;
        this.measures = measures;
        this.cases = cases;
    }

    /** The case's hearings that are not archived, the latest first, at most {@code limit}. */
    public List<KnowledgeItem> ofCase(AuthenticatedUser user, UUID caseId, int limit) {
        try {
            return hearings.listByCase(user, caseId, false).stream().limit(limit).map(HearingKnowledge::item).toList();
        } catch (HearingNotFoundException notVisible) {
            return List.of();
        }
    }

    /** The agenda from {@code from} to {@code to} (inclusive, at most {@value AgendaService#MAX_DAYS} days). */
    public List<KnowledgeItem> agenda(AuthenticatedUser user, LocalDate from, LocalDate to) {
        return agenda.agenda(user, from, to, null).items().stream().map(HearingKnowledge::item).toList();
    }

    /** The coercive measures (active or lifted, not archived) of the case's active defendants. */
    public List<KnowledgeItem> measuresOfCase(AuthenticatedUser user, UUID caseId, String caseCaption) {
        List<KnowledgeItem> items = new ArrayList<>();
        try {
            for (DefendantRef defendant : cases.activeDefendantsOf(caseId)) {
                measures.listByDefendant(user, defendant.id(), false)
                        .forEach(measure -> items.add(measure(measure, defendant.displayName(), caseId, caseCaption)));
            }
        } catch (HearingNotFoundException notVisible) {
            return List.of();
        }
        return items;
    }

    private static KnowledgeItem item(HearingView hearing) {
        KnowledgeText text = head(hearing.typeName(), hearing.typeArticle(), hearing.caseCaption(), hearing.startsAt(),
                        hearing.durationMinutes(), hearing.room(), hearing.judge(), hearing.statusName(),
                        hearing.defendants(), hearing.lawyers())
                .add("Referencia OFIJU", hearing.ofijuReference())
                .add("Pedida por", requestedBy(hearing.requestedBy()))
                .add("Motivo de cancelación", hearing.cancellationReasonName())
                .add("Se celebró como", hearing.heldAsTypeName())
                .add("Resultado", hearing.resultSummary())
                .add("Notas", hearing.notes());
        return new KnowledgeItem(Kind.HEARING, hearing.id(), hearing.caseId(), hearing.caseCaption(),
                title(hearing.typeName(), hearing.startsAt()), text.build());
    }

    private static KnowledgeItem item(AgendaItem hearing) {
        KnowledgeText text = head(hearing.typeName(), hearing.typeArticle(), hearing.caseCaption(), hearing.startsAt(),
                hearing.durationMinutes(), hearing.room(), hearing.judge(), hearing.statusName(),
                hearing.defendants(), hearing.lawyers());
        if (hearing.detainee()) {
            text.line("Hay un imputado detenido");
        }
        if (hearing.hasClash()) {
            text.line("Se superpone con otra audiencia de uno de sus abogados");
        }
        return new KnowledgeItem(Kind.HEARING, hearing.hearingId(), hearing.caseId(), hearing.caseCaption(),
                title(hearing.typeName(), hearing.startsAt()), text.build());
    }

    private static KnowledgeText head(
            String typeName,
            String typeArticle,
            String caseCaption,
            Instant startsAt,
            int durationMinutes,
            String room,
            String judge,
            String statusName,
            List<NamedRef> defendants,
            List<NamedRef> lawyers) {
        return KnowledgeText.lines()
                .add("Audiencia", typeArticle == null ? typeName : typeName + " (" + typeArticle + ")")
                .add("Causa", caseCaption)
                .add("Fecha y hora", KnowledgeText.dayAndTime(startsAt))
                .add("Duración en minutos", durationMinutes)
                .add("Sala", room)
                .add("Juez", judge)
                .add("Estado", statusName)
                .add("Imputados", names(defendants))
                .add("Abogados", names(lawyers));
    }

    private static KnowledgeItem measure(CoerciveMeasureView measure, String defendant, UUID caseId, String caseCaption) {
        KnowledgeText text = KnowledgeText.lines()
                .add("Medida de coerción", measure.measureArticle() == null
                        ? measure.measureName()
                        : measure.measureName() + " (" + measure.measureArticle() + ")")
                .add("Causa", caseCaption)
                .add("Imputado", defendant)
                .add("Vigente", KnowledgeText.yesNo(measure.active()))
                .add("Desde", KnowledgeText.day(measure.startsOn()))
                .add("Hasta", KnowledgeText.day(measure.endsOn()))
                .add("Próxima revisión", KnowledgeText.day(measure.nextReviewOn()))
                .add("Levantada el", KnowledgeText.day(measure.liftedOn()))
                .add("Lugar de detención", measure.detentionPlace())
                .add("Condiciones", measure.conditions())
                .add("Riesgos procesales", measure.proceduralRisks().stream().map(CodeName::name).collect(Collectors.joining(", ")));
        return new KnowledgeItem(Kind.COERCIVE_MEASURE, measure.id(), caseId, caseCaption,
                measure.measureName() + " · " + defendant, text.build());
    }

    private static String title(String typeName, Instant startsAt) {
        return typeName + " · " + KnowledgeText.dayAndTime(startsAt);
    }

    private static String names(List<NamedRef> refs) {
        return refs.stream().map(NamedRef::name).collect(Collectors.joining(", "));
    }

    private static String requestedBy(RequestedBy requestedBy) {
        if (requestedBy == null) {
            return null;
        }
        return switch (requestedBy) {
            case DEFENCE -> "la defensa";
            case PROSECUTION -> "la fiscalía";
            case PRIVATE_PROSECUTION -> "la querella";
            case COURT -> "el tribunal";
            case OTHER -> "otra parte";
        };
    }
}
