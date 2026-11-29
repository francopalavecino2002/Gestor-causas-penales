package ar.gestorpenal.aiassist;

import java.util.List;

/**
 * A language model that answers a conversation (ADR-0051). The provider behind it is replaceable:
 * the chat only knows this interface.
 */
interface ChatModel {

    /** Whether this installation configured the provider (a key, or a server and a model). */
    boolean available();

    /** Who processes the texts, to say it plainly on screen. */
    String providerName();

    /**
     * @param instructions the rules the model follows; trusted text written by the app
     * @param turns the conversation, oldest first, ending with the user's question and its records
     * @return the answer's text
     * @throws AiProviderException when the provider cannot answer
     */
    String reply(String instructions, List<ChatTurn> turns);

    record ChatTurn(ChatRole role, String text) {}

    enum ChatRole {
        USER,
        ASSISTANT
    }
}
