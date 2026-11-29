package ar.gestorpenal.aiassist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ar.gestorpenal.aiassist.ChatModel.ChatRole;
import ar.gestorpenal.aiassist.ChatModel.ChatTurn;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/** Both chat adapters against a fake server: request shape, where the key goes, answer parsing, errors. */
class ChatModelAdaptersTests {

    private static final List<ChatTurn> TURNS = List.of(
            new ChatTurn(ChatRole.USER, "¿Cuándo es la audiencia?"),
            new ChatTurn(ChatRole.ASSISTANT, "Mañana."),
            new ChatTurn(ChatRole.USER, "Registros: ficticios. Pregunta: ¿En qué sala?"));
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void geminiShouldSendTheTurnsWithTheKeyInAHeaderAndReadTheText() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiChatModel model = new GeminiChatModel(gemini("clave-ficticia"), chat("gemini", "", "", ""), JSON, builder);
        server.expect(requestTo("https://gemini.example.test/v1beta/models/modelo-de-prueba:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "clave-ficticia"))
                .andExpect(content().string(containsString("\"role\":\"model\"")))
                .andExpect(content().string(containsString("Reglas del asistente")))
                .andRespond(withSuccess("""
                        {"candidates": [{"content": {"parts": [{"text": "En la Sala 3 [F2]."}]}}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(model.available()).isTrue();
        assertThat(model.reply("Reglas del asistente", TURNS)).isEqualTo("En la Sala 3 [F2].");
        server.verify();
    }

    @Test
    void geminiShouldBeUnavailableWithoutAKeyAndBusyOverTheLimit() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        assertThat(new GeminiChatModel(gemini(""), chat("gemini", "", "", ""), JSON, RestClient.builder()).available())
                .isFalse();
        GeminiChatModel model = new GeminiChatModel(gemini("clave-ficticia"), chat("gemini", "", "", ""), JSON, builder);
        server.expect(requestTo(startsWith("https://gemini.example.test/"))).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> model.reply("Reglas", TURNS))
                .isInstanceOfSatisfying(AiProviderException.class, exception -> assertThat(exception.busy()).isTrue());
    }

    @Test
    void openAiCompatibleShouldSendASystemMessageAndTheBearerKey() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenAiCompatibleChatModel model = new OpenAiCompatibleChatModel(
                chat("openai-compatible", "modelo-local", "http://localhost:11434/v1", "clave-ficticia"), JSON, builder);
        server.expect(requestTo("http://localhost:11434/v1/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer clave-ficticia"))
                .andExpect(content().string(containsString("\"role\":\"system\"")))
                .andExpect(content().string(containsString("\"role\":\"assistant\"")))
                .andExpect(content().string(containsString("\"model\":\"modelo-local\"")))
                .andRespond(withSuccess("""
                        {"choices": [{"message": {"role": "assistant", "content": "En la Sala 3 [F2]."}}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(model.available()).isTrue();
        assertThat(model.providerName()).isEqualTo("Servidor propio");
        assertThat(model.reply("Reglas", TURNS)).isEqualTo("En la Sala 3 [F2].");
        server.verify();
    }

    @Test
    void openAiCompatibleShouldSendNoKeyWhenThereIsNoneAndRejectAnEmptyAnswer() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenAiCompatibleChatModel model = new OpenAiCompatibleChatModel(
                chat("openai-compatible", "modelo-local", "http://localhost:11434/v1", ""), JSON, builder);
        server.expect(requestTo("http://localhost:11434/v1/chat/completions"))
                .andExpect(headerDoesNotExist("Authorization"))
                .andRespond(withSuccess("{\"choices\": []}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> model.reply("Reglas", TURNS)).isInstanceOf(AiProviderException.class);
    }

    @Test
    void openAiCompatibleShouldBeUnavailableWithoutAServerOrAModel() {
        assertThat(new OpenAiCompatibleChatModel(chat("openai-compatible", "", "http://localhost:11434/v1", ""), JSON,
                        RestClient.builder()).available())
                .isFalse();
    }

    private static AiAssistProperties gemini(String key) {
        return new AiAssistProperties(key, "modelo-de-prueba", "https://gemini.example.test", Duration.ofSeconds(5));
    }

    private static AiChatProperties chat(String provider, String model, String baseUrl, String key) {
        return new AiChatProperties(provider, model, baseUrl, key, "Servidor propio", true, Duration.ofSeconds(5));
    }
}
