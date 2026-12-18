package ar.gestorpenal.casefile;

import ar.gestorpenal.knowledge.KnowledgeItem;
import ar.gestorpenal.knowledge.KnowledgeItem.Kind;
import ar.gestorpenal.knowledge.KnowledgeText;
import ar.gestorpenal.security.AuthenticatedUser;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Cases written as text for the AI assistant's chat (ADR-0051). It goes through {@link CaseService},
 * so the assistant sees exactly the cases the user sees: the firm's own, and a reserved case only for
 * its team and the owner. Not transactional on purpose: each call runs in the service's own
 * read-only transaction, so a case the user cannot see is skipped without rolling back the caller.
 */
@Service
public class CaseKnowledge {

    private final CaseService service;

    CaseKnowledge(CaseService service) {
        this.service = service;
    }

    /** The whole case (defendants, charges, parties, team), or empty when the user cannot see it. */
    public Optional<KnowledgeItem> caseFile(AuthenticatedUser user, UUID caseId) {
        CaseDetail detail;
        try {
            detail = service.get(user, caseId);
        } catch (CaseRecordNotFoundException notVisible) {
            return Optional.empty();
        }
        KnowledgeText text = head(detail.caption(), detail.internalNumber(), detail.mpfLegajo(), detail.ofijuNumber(),
                        detail.pehuenNumber(), detail.circumscriptionName(), detail.stageName(), detail.status(),
                        detail.closingOutcomeName(), detail.reserved(), detail.archived(), detail.summary());
        text.add("Acción", withReference(detail.actionType(), detail.actionArticle()));
        text.add("Representamos a", detail.represents());
        detail.defendants().forEach(defendant -> text.line(defendant(defendant)));
        detail.parties().forEach(party -> text.line("Parte: " + party.displayName() + " (" + party.roleName() + ")"));
        if (!detail.team().isEmpty()) {
            text.add("Equipo", detail.team().stream()
                    .map(member -> member.displayName() + " (" + teamRole(member.role()) + ")")
                    .collect(Collectors.joining(", ")));
        }
        customFields(detail.customFields(), text);
        return Optional.of(item(detail.id(), detail.caption(), text));
    }

    /**
     * Up to {@code limit} cases the user can see that match {@code query} (caption or any number),
     * newest first, archived ones left out; a blank query lists the newest cases. Only the head of
     * each case: call {@link #caseFile} for the rest.
     */
    public List<KnowledgeItem> cases(AuthenticatedUser user, String query, int limit) {
        return service.search(user, query, false, null, 0, limit).items().stream()
                .map(view -> item(view.id(), view.caption(), head(view.caption(), view.internalNumber(), view.mpfLegajo(),
                        view.ofijuNumber(), view.pehuenNumber(), view.circumscriptionName(), view.stageName(),
                        view.status(), view.closingOutcomeName(), view.reserved(), view.archived(), view.summary())))
                .toList();
    }

    private static KnowledgeText head(
            String caption,
            String internalNumber,
            String mpfLegajo,
            String ofijuNumber,
            String pehuenNumber,
            String circumscription,
            String stageName,
            CaseStatus status,
            String closingOutcome,
            boolean reserved,
            boolean archived,
            CaseSummary summary) {
        KnowledgeText text = KnowledgeText.lines()
                .add("Causa", caption)
                .add("Número interno", internalNumber)
                .add("Legajo MPF", mpfLegajo)
                .add("Número OFIJU", ofijuNumber)
                .add("Número PEHUEN", pehuenNumber)
                .add("Circunscripción", circumscription)
                .add("Etapa", stageName)
                .add("Estado", status == null ? null : status(status))
                .add("Resultado", closingOutcome);
        if (reserved) {
            text.line("Causa reservada");
        }
        if (archived) {
            text.line("Causa archivada");
        }
        if (summary != null) {
            if (summary.defendantCount() > 0) {
                text.add("Imputados", summary.defendantCount() + " (" + summary.openDefendantCount() + " con la causa abierta)");
            }
            if (summary.detaineeCount() > 0) {
                text.add("Imputados detenidos", summary.detaineeCount());
            }
            if (summary.nextHearing() != null) {
                text.add("Próxima audiencia", KnowledgeText.dayAndTime(summary.nextHearing().startsAt()));
            }
        }
        return text;
    }

    private static String defendant(DefendantView defendant) {
        KnowledgeText text = KnowledgeText.lines()
                .add("Imputado", defendant.displayName())
                .add("etapa", defendant.stageName())
                .add("estado", status(defendant.status()))
                .add("resultado", defendant.closingOutcomeName())
                .add("cargos formulados el", KnowledgeText.day(defendant.chargesFormulatedOn()))
                .add("lo defiende el estudio", KnowledgeText.yesNo(defendant.defendedByFirm()))
                .add("defensa", defendant.defenceCounselName())
                .add("rebeldía declarada el", KnowledgeText.day(defendant.rebellionDeclaredOn()))
                .add("rebeldía levantada el", KnowledgeText.day(defendant.rebellionLiftedOn()));
        defendant.charges().forEach(charge -> text.add("delito", withReference(charge.offence(), charge.legalReference())));
        return text.build().replace("\n", "; ");
    }

    /** "value (reference)", or just the value; {@code null} without a value. */
    private static String withReference(String value, String reference) {
        if (value == null) {
            return null;
        }
        return reference == null || reference.isBlank() ? value : value + " (" + reference + ")";
    }

    private static void customFields(Map<String, Object> values, KnowledgeText text) {
        if (values == null) {
            return;
        }
        values.forEach((key, value) -> text.add("Campo " + key, value));
    }

    private static KnowledgeItem item(UUID id, String caption, KnowledgeText text) {
        return new KnowledgeItem(Kind.CASE, id, id, caption, caption, text.build());
    }

    private static String status(Enum<?> status) {
        return switch (status.name()) {
            case "ACTIVE" -> "activa";
            case "SUSPENDED" -> "suspendida";
            case "IN_MEDIATION" -> "en mediación";
            case "CLOSED" -> "cerrada";
            default -> status.name();
        };
    }

    private static String teamRole(TeamRole role) {
        return switch (role) {
            case RESPONSIBLE -> "responsable";
            case COLLABORATOR -> "colaborador";
            case PARALEGAL -> "procurador";
        };
    }
}
