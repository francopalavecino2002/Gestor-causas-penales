package ar.gestorpenal.aiassist;

import ar.gestorpenal.aiassist.ChatModel.ChatRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * One question to the assistant (ADR-0051). The conversation lives in the browser and is not stored:
 * the screen sends its last turns, the latest being the user's question.
 *
 * @param caseId the case the chat is about, or {@code null} for everything the user can see
 */
record ChatRequest(
        UUID caseId,
        @NotEmpty @Size(max = ChatRequest.MAX_MESSAGES) List<@NotNull @Valid Message> messages) {

    static final int MAX_MESSAGES = 12;
    static final int QUESTION_MAX = 2_000;
    static final int MESSAGE_MAX = 8_000;

    record Message(@NotNull ChatRole role, @NotBlank @Size(max = MESSAGE_MAX) String text) {}
}
