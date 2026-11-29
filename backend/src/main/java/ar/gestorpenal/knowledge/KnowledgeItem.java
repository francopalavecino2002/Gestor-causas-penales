package ar.gestorpenal.knowledge;

import java.util.UUID;

/**
 * One record of the firm written as plain text for the AI assistant's chat (ADR-0051). Each feature
 * builds its own items through the same permission checks as its screens, so an item exists only if
 * the user who asks may see the record.
 *
 * @param kind what the record is, so the screen can link to it
 * @param id the record's id (the case's id for a case)
 * @param caseId the case it belongs to, or {@code null} (a task without a case)
 * @param caseCaption the caption of that case, or {@code null}
 * @param title a short label for the citation chip, e.g. "Audiencia de control de la acusación · 14/03/2035 09:30"
 * @param text the facts, one per line, in Rioplatense Spanish
 */
public record KnowledgeItem(Kind kind, UUID id, UUID caseId, String caseCaption, String title, String text) {

    public enum Kind {
        CASE,
        HEARING,
        COERCIVE_MEASURE,
        DEADLINE,
        TASK
    }
}
