import { useEffect, useId, useRef, useState, type FormEvent, type KeyboardEvent } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link, useNavigate } from "@tanstack/react-router";
import { CircleAlert, LoaderCircle, RotateCcw, Send, ShieldAlert, Sparkles } from "lucide-react";

import { PageHeader } from "@/components/shell/page-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Label } from "@/components/ui/label";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import {
  CHAT_QUESTION_MAX,
  type ChatAnswer,
  type ChatMessage,
} from "@/features/ai-assist/ai-assist-api";
import { chatErrorMessage } from "@/features/ai-assist/ai-assist-errors";
import { useAiAssist, useAskAssistant } from "@/features/ai-assist/ai-assist-queries";
import { ChatAnswerView } from "@/features/ai-assist/chat-answer";
import { caseQueryOptions } from "@/features/cases/case-queries";
import { CasePicker } from "@/features/hearings/case-picker";
import { useCanEditSettings } from "@/features/settings/settings-hooks";
import { cn } from "@/lib/utils";

/** One turn on screen: the question, or the answer with its sources. */
type Turn = { role: "USER"; text: string } | { role: "ASSISTANT"; answer: ChatAnswer };

const SUGGESTIONS_ALL = [
  "¿Qué audiencias tengo esta semana?",
  "¿Qué plazos vencen en los próximos 7 días?",
  "¿Qué tareas están atrasadas?",
  "¿Qué causas tienen imputados detenidos?",
];

const SUGGESTIONS_CASE = [
  "Resumime la causa",
  "¿Cuándo es la próxima audiencia y qué tengo que preparar?",
  "¿Qué plazos corren en esta causa?",
  "¿Qué medidas de coerción están vigentes?",
];

/** What goes back to the API: the questions and the earlier answers' text. */
function history(turns: Turn[]): ChatMessage[] {
  return turns.map((turn) =>
    turn.role === "USER"
      ? { role: "USER", text: turn.text }
      : { role: "ASSISTANT", text: turn.answer.answer },
  );
}

/** Why the chat cannot be used yet, and who can change it. */
function NotReady({ available }: { available: boolean }) {
  const isOwner = useCanEditSettings();
  return (
    <Alert variant="info" className="max-w-3xl">
      <Sparkles aria-hidden="true" />
      <AlertTitle>
        {available
          ? "El asistente está desactivado en el estudio"
          : "El asistente no está disponible"}
      </AlertTitle>
      <AlertDescription>
        {!available ? (
          <p>Esta instalación no tiene un proveedor de IA configurado para el chat.</p>
        ) : isOwner ? (
          <p>
            Es opcional y viene apagado. Activalo en{" "}
            <Link
              to="/ajustes/ia"
              className="font-semibold text-primary underline underline-offset-4"
            >
              Ajustes › Asistente de IA
            </Link>
            .
          </p>
        ) : (
          <p>Es opcional: la persona titular del estudio decide si lo usan, en Ajustes.</p>
        )}
      </AlertDescription>
    </Alert>
  );
}

/** Everything, or one case: changing it starts a new conversation. */
function ScopeChooser({
  caseId,
  caption,
  onChange,
}: {
  caseId: string | undefined;
  caption: string;
  onChange: (selected: { id: string; caption: string } | null) => void;
}) {
  const id = useId();
  const [picking, setPicking] = useState(false);
  const oneCase = caseId !== undefined || picking;
  const option =
    "flex min-h-11 flex-1 cursor-pointer items-center justify-center gap-2 rounded-md px-3 text-meta font-semibold transition-colors duration-fast ease-out has-checked:bg-card has-checked:text-foreground has-checked:shadow-sm has-focus-visible:outline-3 has-focus-visible:outline-offset-2 has-focus-visible:outline-ring text-muted-foreground";
  return (
    <div className="grid gap-3">
      <fieldset className="grid gap-1.5">
        <legend className="mb-1.5 text-body font-semibold">¿Sobre qué preguntás?</legend>
        <div className="flex max-w-md gap-1 rounded-lg bg-muted p-1">
          <label className={option}>
            <input
              type="radio"
              name={`${id}-scope`}
              className="sr-only"
              checked={!oneCase}
              onChange={() => {
                setPicking(false);
                onChange(null);
              }}
            />
            Todo lo que ves
          </label>
          <label className={option}>
            <input
              type="radio"
              name={`${id}-scope`}
              className="sr-only"
              checked={oneCase}
              onChange={() => setPicking(true)}
            />
            Una causa
          </label>
        </div>
      </fieldset>
      {oneCase && (
        <div className="max-w-xl">
          <CasePicker
            value={caseId ?? ""}
            caption={caption}
            onChange={(selected) => {
              setPicking(selected === null);
              onChange(selected);
            }}
          />
        </div>
      )}
    </div>
  );
}

/**
 * `/asistente`: a free conversation with the AI about what the user can see (ADR-0051), about
 * everything or one case (`?causa=<id>`). Each answer cites the records it used, linked to the
 * case. The conversation lives in this screen only: nothing is stored.
 */
export function AssistantPage({ caseId }: { caseId?: string }) {
  const id = useId();
  const navigate = useNavigate();
  const status = useAiAssist();
  const caseQuery = useQuery({ ...caseQueryOptions(caseId ?? ""), enabled: caseId !== undefined });
  const ask = useAskAssistant();
  const [turns, setTurns] = useState<Turn[]>([]);
  const [draft, setDraft] = useState("");
  const [failed, setFailed] = useState<{ error: unknown } | null>(null);
  const endRef = useRef<HTMLDivElement>(null);
  const caption = caseId ? (caseQuery.data?.caption ?? "") : "";

  useEffect(() => {
    endRef.current?.scrollIntoView?.({ block: "end", behavior: "smooth" });
  }, [turns.length, ask.isPending]);

  const reset = () => {
    setTurns([]);
    setFailed(null);
    ask.reset();
  };

  const changeScope = (selected: { id: string; caption: string } | null) => {
    reset();
    void navigate({ to: "/asistente", search: selected ? { causa: selected.id } : {} });
  };

  const send = (question: string) => {
    const text = question.trim();
    if (!text || ask.isPending) return;
    const asked: Turn[] = [...turns, { role: "USER", text }];
    setTurns(asked);
    setDraft("");
    setFailed(null);
    ask.mutate(
      { caseId: caseId ?? null, messages: history(asked) },
      {
        onSuccess: (answer) => setTurns([...asked, { role: "ASSISTANT", answer }]),
        onError: (error) => {
          // The question goes back to the box, so it can be sent again as it was.
          setTurns(turns);
          setDraft(text);
          setFailed({ error });
        },
      },
    );
  };

  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    send(draft);
  };

  const onKeyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault();
      send(draft);
    }
  };

  const data = status.data;
  const ready = data?.chatAvailable === true && data.enabled;
  const suggestions = caseId ? SUGGESTIONS_CASE : SUGGESTIONS_ALL;
  const tooLong = draft.length > CHAT_QUESTION_MAX;

  return (
    <div className="grid gap-6">
      <PageHeader title="Asistente">
        <p className="max-w-prose">
          Preguntá con tus palabras sobre causas, audiencias, plazos y tareas. Responde solo con lo
          que vos podés ver en el sistema y te dice de dónde sacó cada dato.
        </p>
      </PageHeader>

      {status.isPending ? (
        <Skeleton className="h-40 max-w-3xl rounded-xl" />
      ) : status.isError || !data ? (
        <Alert variant="error" role="alert" className="max-w-3xl">
          <CircleAlert aria-hidden="true" />
          <AlertDescription>No pudimos cargar el asistente. Recargá la página.</AlertDescription>
        </Alert>
      ) : !ready ? (
        <NotReady available={data.chatAvailable} />
      ) : (
        <div className="grid max-w-3xl gap-6">
          <Alert variant="deadline">
            <ShieldAlert aria-hidden="true" />
            <AlertTitle>Te ayuda, no te reemplaza</AlertTitle>
            <AlertDescription>
              <p>
                La IA puede equivocarse u omitir datos. Verificá cada respuesta en la causa y en la
                norma antes de actuar. No guarda la conversación: si salís de esta pantalla, se
                borra.
              </p>
              {data.chatDataUsedForTraining && (
                <p className="mt-1.5">
                  Usalo solo con datos ficticios: con el plan actual, {data.chatProvider} puede usar
                  los textos para entrenar sus modelos.
                </p>
              )}
            </AlertDescription>
          </Alert>

          <ScopeChooser caseId={caseId} caption={caption} onChange={changeScope} />

          <section aria-labelledby={`${id}-conversation`} className="grid gap-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h2 id={`${id}-conversation`} className="text-title font-bold">
                Conversación
              </h2>
              {turns.length > 0 && (
                <Button variant="ghost" onClick={reset} disabled={ask.isPending}>
                  <RotateCcw aria-hidden="true" />
                  Empezá de nuevo
                </Button>
              )}
            </div>

            {turns.length === 0 && !ask.isPending ? (
              <div className="grid gap-2.5">
                <p className="text-meta text-muted-foreground">Podés empezar por acá:</p>
                <ul className="flex flex-wrap gap-2">
                  {suggestions.map((suggestion) => (
                    <li key={suggestion}>
                      <Button
                        variant="outline"
                        className="h-auto py-2 text-left"
                        onClick={() => send(suggestion)}
                      >
                        {suggestion}
                      </Button>
                    </li>
                  ))}
                </ul>
              </div>
            ) : (
              <ol className="grid gap-4" aria-live="polite" aria-busy={ask.isPending}>
                {turns.map((turn, index) =>
                  turn.role === "USER" ? (
                    <li key={index} className="flex justify-end">
                      <p className="max-w-[85%] rounded-xl rounded-br-sm bg-primary px-4 py-2.5 text-body whitespace-pre-wrap text-primary-foreground">
                        <span className="sr-only">Vos: </span>
                        {turn.text}
                      </p>
                    </li>
                  ) : (
                    <li key={index} className="rounded-xl rounded-bl-sm border bg-card p-4">
                      <p className="mb-2 flex items-center gap-1.5 text-small font-semibold text-primary">
                        <Sparkles aria-hidden="true" className="size-4" />
                        Asistente
                      </p>
                      <ChatAnswerView answer={turn.answer} />
                    </li>
                  ),
                )}
                {ask.isPending && (
                  <li
                    role="status"
                    className="flex items-center gap-2 rounded-xl border bg-card p-4 text-meta text-muted-foreground"
                  >
                    <LoaderCircle aria-hidden="true" className="size-4.5 animate-spin" />
                    Buscando en tus registros…
                  </li>
                )}
              </ol>
            )}
            <div ref={endRef} />

            {failed && (
              <Alert variant="error" role="alert">
                <CircleAlert aria-hidden="true" />
                <AlertDescription>{chatErrorMessage(failed.error)}</AlertDescription>
              </Alert>
            )}

            <form onSubmit={onSubmit} className="grid gap-2">
              <Label htmlFor={`${id}-question`}>Tu pregunta</Label>
              <Textarea
                id={`${id}-question`}
                value={draft}
                onChange={(event) => setDraft(event.target.value)}
                onKeyDown={onKeyDown}
                rows={2}
                className="min-h-20"
                placeholder={
                  caseId
                    ? "Por ejemplo: ¿qué se resolvió en la última audiencia?"
                    : "Por ejemplo: ¿qué tengo el jueves?"
                }
                aria-invalid={tooLong ? true : undefined}
                aria-describedby={`${id}-hint`}
              />
              <div className="flex flex-wrap items-center justify-between gap-3">
                <p
                  id={`${id}-hint`}
                  className={cn("text-small text-muted-foreground", tooLong && "text-destructive")}
                >
                  {tooLong
                    ? `Son ${draft.length.toLocaleString("es-AR")} caracteres: el máximo es 2.000.`
                    : "Enter envía; Mayús + Enter baja de línea."}
                </p>
                <Button type="submit" disabled={ask.isPending || !draft.trim() || tooLong}>
                  {ask.isPending ? (
                    <LoaderCircle aria-hidden="true" className="animate-spin" />
                  ) : (
                    <Send aria-hidden="true" />
                  )}
                  Preguntá
                </Button>
              </div>
            </form>
          </section>
        </div>
      )}
    </div>
  );
}
