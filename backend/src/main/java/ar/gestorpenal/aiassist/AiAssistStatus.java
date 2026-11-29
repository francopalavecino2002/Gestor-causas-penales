package ar.gestorpenal.aiassist;

/**
 * @param available this installation has an AI provider for the hearing drafts
 * @param enabled the firm's owner turned the assistance on; a feature only works when it is available too
 * @param provider who processes the hearing drafts' text, so the screen can say it plainly
 * @param chatAvailable this installation has a provider for the chat (ADR-0051)
 * @param chatProvider who processes the chat's texts
 * @param chatDataUsedForTraining the chat provider's terms let it train on the texts: the screens warn about it
 */
record AiAssistStatus(
        boolean available,
        boolean enabled,
        String provider,
        boolean chatAvailable,
        String chatProvider,
        boolean chatDataUsedForTraining) {}
