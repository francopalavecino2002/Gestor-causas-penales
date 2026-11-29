package ar.gestorpenal.aiassist;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * The chat with any server that speaks the OpenAI chat completions API ({@code POST /chat/completions}):
 * a local Ollama or llama.cpp server keeps every text on the firm's own machine. The key, when there
 * is one, goes in the {@code Authorization} header; nothing is logged.
 */
@Component
@ConditionalOnProperty(name = "app.ai.chat.provider", havingValue = "openai-compatible")
class OpenAiCompatibleChatModel implements ChatModel {

    private final RestClient client;
    private final JsonMapper jsonMapper;
    private final AiChatProperties properties;

    @Autowired
    OpenAiCompatibleChatModel(AiChatProperties properties, JsonMapper jsonMapper) {
        this(properties, jsonMapper, RestClient.builder().requestFactory(requestFactory(properties)));
    }

    OpenAiCompatibleChatModel(AiChatProperties properties, JsonMapper jsonMapper, RestClient.Builder builder) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.client = builder.baseUrl(properties.baseUrl()).build();
    }

    private static SimpleClientHttpRequestFactory requestFactory(AiChatProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.timeout());
        factory.setReadTimeout(properties.timeout());
        return factory;
    }

    @Override
    public boolean available() {
        return !properties.baseUrl().isBlank() && !properties.model().isBlank();
    }

    @Override
    public String providerName() {
        return properties.providerName();
    }

    @Override
    public String reply(String instructions, List<ChatTurn> turns) {
        String answer;
        try {
            RestClient.RequestBodySpec request = client.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON);
            if (!properties.apiKey().isBlank()) {
                request.header("Authorization", "Bearer " + properties.apiKey());
            }
            answer = request.body(jsonMapper.writeValueAsString(requestBody(properties.model(), instructions, turns)))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException exception) {
            boolean busy = exception.getStatusCode().isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS);
            throw new AiProviderException("The chat provider answered HTTP " + exception.getStatusCode().value(), busy);
        } catch (RestClientException exception) {
            throw new AiProviderException("The chat provider could not be reached", exception);
        }
        try {
            String text = jsonMapper.readValue(answer, CompletionResponse.class).firstText();
            if (text == null) {
                throw new AiProviderException("The chat provider answered without text", false);
            }
            return text;
        } catch (JacksonException exception) {
            throw new AiProviderException("The chat provider answered something that is not the expected JSON", exception);
        }
    }

    static Map<String, Object> requestBody(String model, String instructions, List<ChatTurn> turns) {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", instructions));
        turns.forEach(turn -> messages.add(
                Map.of("role", turn.role() == ChatRole.USER ? "user" : "assistant", "content", turn.text())));
        return Map.of(
                "model", model,
                "messages", messages,
                "temperature", 0.2,
                "max_tokens", GeminiChatModel.MAX_OUTPUT_TOKENS);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record CompletionResponse(List<Choice> choices) {

        String firstText() {
            if (choices == null || choices.isEmpty() || choices.getFirst().message() == null) {
                return null;
            }
            String content = choices.getFirst().message().content();
            return content == null || content.isBlank() ? null : content;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Choice(Message message) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(String role, String content) {}
}
