package ar.gestorpenal.aiassist;

import static org.assertj.core.api.Assertions.assertThat;

import ar.gestorpenal.knowledge.KnowledgeItem;
import ar.gestorpenal.knowledge.KnowledgeItem.Kind;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Citations: renumbered in order of appearance, invented labels dropped, old numbers stripped. */
class ChatAnswersTests {

    private ChatContext context;
    private KnowledgeItem caseFile;
    private KnowledgeItem hearing;

    @BeforeEach
    void setUp() {
        UUID caseId = UUID.randomUUID();
        caseFile = new KnowledgeItem(Kind.CASE, caseId, caseId, "Ficticio s/ prueba", "Ficticio s/ prueba", "Causa: Ficticio s/ prueba");
        hearing = new KnowledgeItem(Kind.HEARING, UUID.randomUUID(), caseId, "Ficticio s/ prueba",
                "Control de la acusación · 14/03/2035 09:30", "Audiencia: Control de la acusación");
        context = new ChatContext();
        context.add(caseFile);
        context.add(hearing);
    }

    @Test
    void shouldNumberTheCitedRecordsInTheOrderTheyAppear() {
        ChatAnswers.Cited cited = ChatAnswers.cite("La audiencia es el 14/03 [F2]. La causa sigue [F1].", context);

        assertThat(cited.text()).isEqualTo("La audiencia es el 14/03 [1]. La causa sigue [2].");
        assertThat(cited.sources()).containsExactly(hearing, caseFile);
    }

    @Test
    void shouldSplitAGroupOfLabelsAndReuseANumber() {
        ChatAnswers.Cited cited = ChatAnswers.cite("Dato [F1, F2]. Otro dato [F1; F1].", context);

        assertThat(cited.text()).isEqualTo("Dato [1][2]. Otro dato [1].");
        assertThat(cited.sources()).containsExactly(caseFile, hearing);
    }

    @Test
    void shouldDropALabelThatWasNotSent() {
        ChatAnswers.Cited cited = ChatAnswers.cite("Un dato inventado [F9]. Uno real [F0, F1].", context);

        assertThat(cited.text()).isEqualTo("Un dato inventado. Uno real [1].");
        assertThat(cited.sources()).containsExactly(caseFile);
    }

    @Test
    void shouldLeaveAnAnswerWithoutLabelsAsItIs() {
        ChatAnswers.Cited cited = ChatAnswers.cite("No encontré ese dato en tus registros.", context);

        assertThat(cited.text()).isEqualTo("No encontré ese dato en tus registros.");
        assertThat(cited.sources()).isEmpty();
    }

    @Test
    void shouldStripTheNumbersOfAnEarlierAnswer() {
        assertThat(ChatAnswers.withoutCitations("Es mañana [1][2]. Sala 3 [3].")).isEqualTo("Es mañana. Sala 3.");
    }

    @Test
    void shouldStopAddingRecordsWhenTheBudgetIsSpent() {
        ChatContext small = new ChatContext();
        String big = "x".repeat(ChatContext.MAX_ITEM_CHARS);
        int added = 0;
        for (int i = 0; i < 100; i++) {
            if (small.add(new KnowledgeItem(Kind.TASK, UUID.randomUUID(), null, null, "Tarea", big))) {
                added++;
            }
        }

        assertThat(added).isLessThan(100);
        assertThat(small.block().length()).isLessThanOrEqualTo(ChatContext.MAX_CHARS + 200);
        assertThat(small.add(caseFile)).isTrue();
        assertThat(small.add(caseFile)).isFalse();
    }

    @Test
    void shouldSearchByTheMeaningfulWordsOfTheQuestion() {
        assertThat(ChatRetrieval.searchWords("¿Cuándo es la próxima audiencia de Gómez en la causa 4521/2025?"))
                .containsExactly("gómez", "4521", "2025");
    }
}
