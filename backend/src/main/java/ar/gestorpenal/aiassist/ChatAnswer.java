package ar.gestorpenal.aiassist;

import ar.gestorpenal.knowledge.KnowledgeItem.Kind;
import java.util.List;
import java.util.UUID;

/**
 * The assistant's answer (ADR-0051): text with numbered citations ({@code [1]}) of the records it used.
 *
 * @param consulted how many records were sent to the model for this question
 * @param caseCaption the caption of the case the chat is about, or {@code null} for everything
 * @param disclaimer the reminder every answer carries: the lawyer checks
 */
record ChatAnswer(String answer, List<Source> sources, int consulted, String caseCaption, String disclaimer) {

    static final String DISCLAIMER =
            "Respuesta generada por IA a partir de tus registros: puede equivocarse u omitir datos. "
                    + "Verificá en la causa y en la norma antes de actuar.";

    /** A cited record; the screen links it to the case (or to Tareas for a task without a case). */
    record Source(int number, Kind kind, UUID id, UUID caseId, String caseCaption, String title) {}
}
