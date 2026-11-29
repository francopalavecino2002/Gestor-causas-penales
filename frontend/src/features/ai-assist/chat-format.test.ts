import { describe, expect, it } from "vitest";

import type { ChatSource } from "@/features/ai-assist/ai-assist-api";
import { answerBlocks, lineParts } from "@/features/ai-assist/chat-format";

const HEARING: ChatSource = {
  number: 1,
  kind: "HEARING",
  id: "h1",
  caseId: "c1",
  caseCaption: "Ficticio s/ robo",
  title: "Control de la acusación · 02/12/2026 10:15",
};

describe("lineParts", () => {
  it("turns the citations of known sources into links and leaves unknown numbers as text", () => {
    expect(lineParts("Es el **martes** [1], no el jueves [7].", [HEARING])).toEqual([
      { kind: "text", text: "Es el " },
      { kind: "bold", text: "martes" },
      { kind: "text", text: " " },
      { kind: "citation", source: HEARING },
      { kind: "text", text: ", no el jueves [7]." },
    ]);
  });
});

describe("answerBlocks", () => {
  it("groups lines into paragraphs and lists", () => {
    const blocks = answerBlocks(
      "## Resumen\nTenés dos audiencias:\n\n- Control [1]\n- Juicio\n\n1. Primero\n2. Después",
      [HEARING],
    );

    expect(blocks.map((block) => block.kind)).toEqual(["paragraph", "paragraph", "list", "list"]);
    expect(blocks[0]).toEqual({ kind: "paragraph", parts: [{ kind: "bold", text: "Resumen" }] });
    expect(blocks[2]).toMatchObject({ kind: "list", ordered: false });
    expect(blocks[3]).toMatchObject({ kind: "list", ordered: true });
  });
});
