import { Link } from "@tanstack/react-router";
import { Sparkles } from "lucide-react";

import { Button } from "@/components/ui/button";
import { useAiAssist } from "@/features/ai-assist/ai-assist-queries";

/** "Preguntale a la IA" on a case: opens the assistant about that case, only when it can answer. */
export function AskAboutCaseLink({ caseId }: { caseId: string }) {
  const { data } = useAiAssist();
  if (!data?.chatAvailable || !data.enabled) return null;
  return (
    <Button variant="outline" asChild>
      <Link to="/asistente" search={{ causa: caseId }}>
        <Sparkles aria-hidden="true" />
        Preguntale a la IA
      </Link>
    </Button>
  );
}
