package ar.gestorpenal.aiassist;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The language model behind the assistant's chat (ADR-0051). {@code gemini} reuses the installation's
 * Gemini key ({@code app.ai.gemini-api-key}); {@code openai-compatible} talks to any server with the
 * OpenAI chat completions API, such as a local Ollama, so no text leaves the firm's own server.
 *
 * @param provider {@code gemini} or {@code openai-compatible}
 * @param model the model id; blank means the Gemini model of {@code app.ai.gemini-model}
 * @param baseUrl the OpenAI-compatible server, e.g. {@code http://localhost:11434/v1}
 * @param apiKey the OpenAI-compatible key; blank when the server needs none (Ollama)
 * @param providerName how the screens name an OpenAI-compatible provider
 * @param dataUsedForTraining the provider's terms let it use the texts to train its models (true for
 *     Gemini's free tier): the screens warn about it
 * @param timeout how long to wait for an answer; a chat answer is longer than a hearing draft
 */
@ConfigurationProperties("app.ai.chat")
record AiChatProperties(
        @DefaultValue("gemini") String provider,
        @DefaultValue("") String model,
        @DefaultValue("") String baseUrl,
        @DefaultValue("") String apiKey,
        @DefaultValue("Proveedor compatible con OpenAI") String providerName,
        @DefaultValue("true") boolean dataUsedForTraining,
        @DefaultValue("45s") Duration timeout) {}
