import type { ChatSource } from "@/features/ai-assist/ai-assist-api";

/** A run of an answer's line: plain text, bold text, or a citation of a source. */
export type AnswerPart =
  | { kind: "text"; text: string }
  | { kind: "bold"; text: string }
  | { kind: "citation"; source: ChatSource };

/** A block of the answer: a paragraph or a bulleted or numbered list. */
export type AnswerBlock =
  | { kind: "paragraph"; parts: AnswerPart[] }
  | { kind: "list"; ordered: boolean; items: AnswerPart[][] };

const CITATION = /\[(\d+)\]/g;
const BOLD = /\*\*(.+?)\*\*/g;
const BULLET = /^\s*[-*•]\s+(.*)$/;
const NUMBERED = /^\s*\d+[.)]\s+(.*)$/;
const HEADING = /^\s*#{1,6}\s+(.*)$/;

/** `**bold**` and plain text. Anything else of Markdown is shown as typed. */
function inline(text: string): AnswerPart[] {
  const parts: AnswerPart[] = [];
  let last = 0;
  for (const match of text.matchAll(BOLD)) {
    if (match.index > last) parts.push({ kind: "text", text: text.slice(last, match.index) });
    parts.push({ kind: "bold", text: match[1] ?? "" });
    last = match.index + match[0].length;
  }
  if (last < text.length) parts.push({ kind: "text", text: text.slice(last) });
  return parts;
}

/** A line's runs, with each `[n]` of a known source turned into a citation. */
export function lineParts(line: string, sources: ChatSource[]): AnswerPart[] {
  const byNumber = new Map(sources.map((source) => [source.number, source]));
  const parts: AnswerPart[] = [];
  let last = 0;
  for (const match of line.matchAll(CITATION)) {
    const source = byNumber.get(Number(match[1]));
    if (!source) continue;
    if (match.index > last) parts.push(...inline(line.slice(last, match.index)));
    parts.push({ kind: "citation", source });
    last = match.index + match[0].length;
  }
  if (last < line.length) parts.push(...inline(line.slice(last)));
  return parts;
}

/**
 * The answer as paragraphs and lists. The model writes light Markdown: blank lines between
 * paragraphs, "- " or "1. " for lists, `**` for emphasis; a `#` heading becomes a bold line.
 */
export function answerBlocks(answer: string, sources: ChatSource[]): AnswerBlock[] {
  const blocks: AnswerBlock[] = [];
  let paragraph: string[] = [];
  const flush = () => {
    if (paragraph.length > 0) {
      blocks.push({ kind: "paragraph", parts: lineParts(paragraph.join(" "), sources) });
      paragraph = [];
    }
  };
  for (const line of answer.split("\n")) {
    const heading = HEADING.exec(line);
    if (heading) {
      flush();
      blocks.push({ kind: "paragraph", parts: [{ kind: "bold", text: heading[1] ?? "" }] });
      continue;
    }
    const bullet = BULLET.exec(line);
    const numbered = bullet ? null : NUMBERED.exec(line);
    const item = bullet?.[1] ?? numbered?.[1];
    if (item !== undefined) {
      flush();
      const ordered = numbered !== null;
      const previous = blocks.at(-1);
      const parts = lineParts(item, sources);
      if (previous?.kind === "list" && previous.ordered === ordered) previous.items.push(parts);
      else blocks.push({ kind: "list", ordered, items: [parts] });
    } else if (line.trim() === "") {
      flush();
    } else {
      paragraph.push(line.trim());
    }
  }
  flush();
  return blocks;
}

const KIND_LABELS: Record<ChatSource["kind"], string> = {
  CASE: "Causa",
  HEARING: "Audiencia",
  COERCIVE_MEASURE: "Medida de coerción",
  DEADLINE: "Plazo",
  TASK: "Tarea",
};

export function sourceKindLabel(kind: ChatSource["kind"]): string {
  return KIND_LABELS[kind];
}
