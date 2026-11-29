package ar.gestorpenal.aiassist;

/** The conversation sent to the chat cannot be answered as it is (for example, it does not end with a question). */
class InvalidChatException extends RuntimeException {

    InvalidChatException(String message) {
        super(message);
    }
}
