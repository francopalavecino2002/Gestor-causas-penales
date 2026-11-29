package ar.gestorpenal.aiassist;

import ar.gestorpenal.aiassist.GeminiHearingNotificationReader.GenerateContentResponse;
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
 * The chat with Google's Gemini API ({@code generateContent}), with the installation's Gemini key in
 * a header. Neither the conversation nor the answer is logged.
 */
@Component
@ConditionalOnProperty(name = "app.ai.chat.provider", havingValue = "gemini", matchIfMissing = true)
class GeminiChatModel implements ChatModel {

    static final int MAX_OUTPUT_TOKENS = 1500;

    private final RestClient client;
    private final JsonMapper jsonMapper;
    private final AiAssistProperties gemini;
    private final String model;

    @Autowired
    GeminiChatModel(AiAssistProperties gemini, AiChatProperties chat, JsonMapper jsonMapper) {
        this(gemini, chat, jsonMapper, RestClient.builder().requestFactory(requestFactory(chat)));
    }

    GeminiChatModel(AiAssistProperties gemini, AiChatProperties chat, JsonMapper jsonMapper, RestClient.Builder builder) {
        this.gemini = gemini;
        this.jsonMapper = jsonMapper;
        this.model = chat.model() == null || chat.model().isBlank() ? gemini.geminiModel() : chat.model();
        this.client = builder.baseUrl(gemini.geminiBaseUrl()).build();
    }

    private static SimpleClientHttpRequestFactory requestFactory(AiChatProperties chat) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(chat.timeout());
        factory.setReadTimeout(chat.timeout());
        return factory;
    }

    @Override
    public boolean available() {
        return gemini.configured();
    }

    @Override
    public String providerName() {
        return AiAssistService.PROVIDER;
    }

    @Override
    public String reply(String instructions, List<ChatTurn> turns) {
        String answer;
        try {
            answer = client.post()
                    .uri("/v1beta/models/{model}:generateContent", model)
                    .header("x-goog-api-key", gemini.geminiApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(jsonMapper.writeValueAsString(requestBody(instructions, turns)))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException exception) {
            boolean busy = exception.getStatusCode().isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS);
            throw new AiProviderException("Gemini answered HTTP " + exception.getStatusCode().value(), busy);
        } catch (RestClientException exception) {
            throw new AiProviderException("Gemini could not be reached", exception);
        }
        try {
            String text = jsonMapper.readValue(answer, GenerateContentResponse.class).firstText();
            if (text == null) {
                throw new AiProviderException("Gemini answered without text", false);
            }
            return text;
        } catch (JacksonException exception) {
            throw new AiProviderException("Gemini answered something that is not the expected JSON", exception);
        }
    }

    static Map<String, Object> requestBody(String instructions, List<ChatTurn> turns) {
        List<Map<String, Object>> contents = turns.stream()
                .map(turn -> Map.<String, Object>of(
                        "role", turn.role() == ChatRole.USER ? "user" : "model",
                        "parts", List.of(Map.of("text", turn.text()))))
                .toList();
        return Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", instructions))),
                "contents", contents,
                "generationConfig", Map.of("temperature", 0.2, "maxOutputTokens", MAX_OUTPUT_TOKENS));
    }
}
