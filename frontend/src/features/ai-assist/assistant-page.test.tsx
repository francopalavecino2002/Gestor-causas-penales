import { fireEvent, screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";

import type { AiAssistStatus, ChatAnswer } from "@/features/ai-assist/ai-assist-api";
import { json, signedIn } from "@/test/mock-api";
import { renderApp } from "@/test/render-app";

const ON: AiAssistStatus = {
  available: true,
  enabled: true,
  provider: "Google Gemini",
  chatAvailable: true,
  chatProvider: "Google Gemini",
  chatDataUsedForTraining: true,
};

const CASE_ID = "a0000000-0000-4000-8000-000000000003";

const ANSWER: ChatAnswer = {
  answer: "Mañana a las 10:00 tenés el control de la acusación [1].\n\n- Sala 4 [1]",
  sources: [
    {
      number: 1,
      kind: "HEARING",
      id: "h0000000-0000-4000-8000-000000000001",
      caseId: CASE_ID,
      caseCaption: "Ficticio s/ robo",
      title: "Control de acusación · 24/11/2026 10:00",
    },
  ],
  consulted: 12,
  caseCaption: null,
  disclaimer: "Respuesta generada por IA: verificá en la causa.",
};

describe("assistant page", () => {
  it("answers a question with its sources linked to the case and sends the whole conversation", async () => {
    const bodies: unknown[] = [];
    signedIn(undefined, {
      "GET /api/v1/ai-assist": () => json(200, ON),
      "POST /api/v1/ai-assist/chat": (request) => {
        bodies.push(request.body);
        return json(200, ANSWER);
      },
    });
    renderApp("/asistente");

    expect(await screen.findByRole("heading", { level: 1, name: "Asistente" })).toBeInTheDocument();
    expect(await screen.findByText("Te ayuda, no te reemplaza")).toBeInTheDocument();
    expect(
      screen.getByText(/Google Gemini puede usar los textos para entrenar/),
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "¿Qué audiencias tengo esta semana?" }));

    const citation = await screen.findAllByRole("link", { name: /Fuente 1: Audiencia/ });
    expect(citation[0]).toHaveAttribute("href", `/causas/${CASE_ID}`);
    expect(screen.getByText("Fuentes")).toBeInTheDocument();
    expect(screen.getByText(/Leyó 12 registros/)).toBeInTheDocument();
    expect(bodies[0]).toEqual({
      caseId: null,
      messages: [{ role: "USER", text: "¿Qué audiencias tengo esta semana?" }],
    });

    const box = screen.getByLabelText("Tu pregunta");
    fireEvent.change(box, { target: { value: "¿Y en qué sala?" } });
    fireEvent.keyDown(box, { key: "Enter" });

    await screen.findByText("¿Y en qué sala?");
    await screen.findAllByText(/Mañana a las 10:00/);
    expect(bodies[1]).toEqual({
      caseId: null,
      messages: [
        { role: "USER", text: "¿Qué audiencias tengo esta semana?" },
        { role: "ASSISTANT", text: ANSWER.answer },
        { role: "USER", text: "¿Y en qué sala?" },
      ],
    });
  });

  it("puts the question back in the box when the provider is busy", async () => {
    signedIn(undefined, {
      "GET /api/v1/ai-assist": () => json(200, ON),
      "POST /api/v1/ai-assist/chat": () =>
        json(503, { type: "/problems/ai-provider-busy", status: 503 }),
    });
    renderApp("/asistente");

    const box = await screen.findByLabelText("Tu pregunta");
    fireEvent.change(box, { target: { value: "¿Qué tengo mañana?" } });
    fireEvent.click(screen.getByRole("button", { name: "Preguntá" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(/El servicio de IA está ocupado/);
    expect(box).toHaveValue("¿Qué tengo mañana?");
  });

  it("explains that the firm has it turned off", async () => {
    signedIn(undefined, { "GET /api/v1/ai-assist": () => json(200, { ...ON, enabled: false }) });
    renderApp("/asistente");

    expect(
      await screen.findByText("El asistente está desactivado en el estudio"),
    ).toBeInTheDocument();
    expect(screen.queryByLabelText("Tu pregunta")).not.toBeInTheDocument();
  });

  it("asks about one case from the link of the case screen", async () => {
    const bodies: { caseId: string | null }[] = [];
    signedIn(undefined, {
      "GET /api/v1/ai-assist": () => json(200, ON),
      "POST /api/v1/ai-assist/chat": (request) => {
        bodies.push(request.body as { caseId: string | null });
        return json(200, { ...ANSWER, caseCaption: "Ficticio s/ robo" });
      },
    });
    renderApp(`/asistente?causa=${CASE_ID}`);

    const scope = await screen.findByRole("group", { name: "¿Sobre qué preguntás?" });
    expect(within(scope).getByRole("radio", { name: "Una causa" })).toBeChecked();
    fireEvent.click(await screen.findByRole("button", { name: "Resumime la causa" }));

    await screen.findAllByRole("link", { name: /Fuente 1/ });
    expect(bodies[0]?.caseId).toBe(CASE_ID);
  });
});
