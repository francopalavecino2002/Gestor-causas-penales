import type { ReactNode } from "react";
import { Link } from "@tanstack/react-router";
import { Folder, Gavel, Hourglass, ListChecks, ShieldAlert, type LucideIcon } from "lucide-react";

import type { ChatAnswer, ChatSource } from "@/features/ai-assist/ai-assist-api";
import { answerBlocks, sourceKindLabel, type AnswerPart } from "@/features/ai-assist/chat-format";

const KIND_ICONS: Record<ChatSource["kind"], LucideIcon> = {
  CASE: Folder,
  HEARING: Gavel,
  COERCIVE_MEASURE: ShieldAlert,
  DEADLINE: Hourglass,
  TASK: ListChecks,
};

/** Where a source opens: its case, or Tareas for a task without a case. */
function SourceLink({
  source,
  className,
  children,
  label,
}: {
  source: ChatSource;
  className: string;
  children: ReactNode;
  label?: string;
}) {
  if (source.caseId) {
    return (
      <Link
        to="/causas/$caseId"
        params={{ caseId: source.caseId }}
        className={className}
        aria-label={label}
      >
        {children}
      </Link>
    );
  }
  return (
    <Link to="/tareas" className={className} aria-label={label}>
      {children}
    </Link>
  );
}

function Parts({ parts }: { parts: AnswerPart[] }) {
  return parts.map((part, index) => {
    if (part.kind === "bold") return <strong key={index}>{part.text}</strong>;
    if (part.kind === "text") return <span key={index}>{part.text}</span>;
    return (
      <SourceLink
        key={index}
        source={part.source}
        label={`Fuente ${part.source.number}: ${sourceKindLabel(part.source.kind)}, ${part.source.title}`}
        className="mx-0.5 inline-flex min-w-6 items-center justify-center rounded-md border border-primary/40 bg-accent px-1.5 align-baseline text-small font-semibold text-primary tabular-nums no-underline hover:bg-primary hover:text-primary-foreground focus-visible:outline-3 focus-visible:outline-offset-2 focus-visible:outline-ring"
      >
        {part.source.number}
      </SourceLink>
    );
  });
}

/** An answer of the assistant: the text with its citations, the sources and the reminder. */
export function ChatAnswerView({ answer }: { answer: ChatAnswer }) {
  const blocks = answerBlocks(answer.answer, answer.sources);
  return (
    <div className="grid gap-3">
      <div className="grid gap-2.5 text-body">
        {blocks.map((block, index) =>
          block.kind === "paragraph" ? (
            <p key={index}>
              <Parts parts={block.parts} />
            </p>
          ) : block.ordered ? (
            <ol key={index} className="grid list-decimal gap-1 pl-6">
              {block.items.map((item, itemIndex) => (
                <li key={itemIndex}>
                  <Parts parts={item} />
                </li>
              ))}
            </ol>
          ) : (
            <ul key={index} className="grid list-disc gap-1 pl-6">
              {block.items.map((item, itemIndex) => (
                <li key={itemIndex}>
                  <Parts parts={item} />
                </li>
              ))}
            </ul>
          ),
        )}
      </div>

      {answer.sources.length > 0 && (
        <div className="grid gap-1.5">
          <p className="text-small font-semibold text-muted-foreground">Fuentes</p>
          <ol className="grid gap-1.5">
            {answer.sources.map((source) => {
              const Icon = KIND_ICONS[source.kind];
              return (
                <li key={source.number}>
                  <SourceLink
                    source={source}
                    className="flex min-h-11 items-center gap-3 rounded-lg border bg-card px-3 py-2 transition-colors duration-fast ease-out hover:bg-accent focus-visible:outline-3 focus-visible:outline-offset-2 focus-visible:outline-ring"
                  >
                    <span className="inline-flex size-6 shrink-0 items-center justify-center rounded-md bg-accent text-small font-semibold text-primary tabular-nums">
                      {source.number}
                    </span>
                    <Icon aria-hidden="true" className="size-4.5 shrink-0 text-muted-foreground" />
                    <span className="grid min-w-0">
                      <span className="text-meta font-semibold">
                        <span className="sr-only">{sourceKindLabel(source.kind)}: </span>
                        {source.title}
                      </span>
                      {source.caseCaption && source.kind !== "CASE" && (
                        <span className="truncate text-small text-muted-foreground">
                          {source.caseCaption}
                        </span>
                      )}
                    </span>
                  </SourceLink>
                </li>
              );
            })}
          </ol>
        </div>
      )}

      <p className="text-small text-muted-foreground">
        {answer.disclaimer} Leyó {answer.consulted}{" "}
        {answer.consulted === 1 ? "registro" : "registros"}.
      </p>
    </div>
  );
}
