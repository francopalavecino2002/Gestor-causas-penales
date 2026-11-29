import { apiFetch } from "@/lib/api";

/** The optional AI assistance (ADR-0033): it works only when both flags are true. */
export interface AiAssistStatus {
  /** This installation has a provider configured. */
  available: boolean;
  /** The firm's owner turned it on. */
  enabled: boolean;
  /** Who processes the text, to say it plainly on screen. */
  provider: string;
  /** This installation has a provider for the chat (ADR-0051). */
  chatAvailable: boolean;
  /** Who processes the chat's texts. */
  chatProvider: string;
  /** The chat provider's terms let it train on the texts: the screens warn about it. */
  chatDataUsedForTraining: boolean;
}

/** One turn of the conversation. It lives only in the browser: nothing is stored on the server. */
export interface ChatMessage {
  role: "USER" | "ASSISTANT";
  text: string;
}

export type ChatSourceKind = "CASE" | "HEARING" | "COERCIVE_MEASURE" | "DEADLINE" | "TASK";

/** A record the answer cites as `[number]`. */
export interface ChatSource {
  number: number;
  kind: ChatSourceKind;
  id: string;
  /** The case it belongs to; null only for a task without a case. */
  caseId: string | null;
  caseCaption: string | null;
  title: string;
}

export interface ChatAnswer {
  /** The text, with citations written as `[1]`, `[2]`... */
  answer: string;
  sources: ChatSource[];
  /** How many records the AI read for this question. */
  consulted: number;
  /** The case the chat is about, or null for everything the user can see. */
  caseCaption: string | null;
  disclaimer: string;
}

/** A hearing read from a notification: every field may be missing, nothing is saved. */
export interface HearingDraft {
  typeCode: string | null;
  /** yyyy-MM-dd, Neuquén time. */
  date: string | null;
  /** HH:mm, Neuquén time. */
  time: string | null;
  durationMinutes: number | null;
  room: string | null;
  judge: string | null;
  ofijuReference: string | null;
  /** The fields above that could not be read. */
  missing: string[];
}

export const NOTIFICATION_TEXT_MAX = 20_000;

/** The longest question the API takes. */
export const CHAT_QUESTION_MAX = 2_000;
/** The API takes the last 12 turns; older ones are left out of what is sent. */
export const CHAT_HISTORY_MAX = 12;
/** The API takes turns up to this length; a longer earlier answer is cut before it is sent back. */
export const CHAT_MESSAGE_MAX = 8_000;

export function fetchAiAssist(signal?: AbortSignal): Promise<AiAssistStatus> {
  return apiFetch<AiAssistStatus>("/api/v1/ai-assist", { signal });
}

export function changeAiAssist(enabled: boolean): Promise<AiAssistStatus> {
  return apiFetch<AiAssistStatus>("/api/v1/ai-assist", { method: "PUT", body: { enabled } });
}

export function requestHearingDraft(caseId: string, text: string): Promise<HearingDraft> {
  return apiFetch<HearingDraft>(`/api/v1/cases/${caseId}/hearing-drafts`, {
    method: "POST",
    body: { text },
  });
}

/** One question to the assistant, about one case or (caseId null) everything the user can see. */
export function askAssistant(caseId: string | null, messages: ChatMessage[]): Promise<ChatAnswer> {
  const recent = messages
    .slice(-CHAT_HISTORY_MAX)
    .map((message) => ({ ...message, text: message.text.slice(0, CHAT_MESSAGE_MAX) }));
  return apiFetch<ChatAnswer>("/api/v1/ai-assist/chat", {
    method: "POST",
    body: { caseId, messages: recent },
  });
}
