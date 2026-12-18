import {
  Calculator,
  Calendar,
  Folder,
  Hourglass,
  ListChecks,
  Newspaper,
  Settings,
  Sparkles,
  Users,
  type LucideIcon,
} from "lucide-react";

export interface NavItem {
  to:
    | "/"
    | "/causas"
    | "/plazos"
    | "/tareas"
    | "/novedades"
    | "/asistente"
    | "/personas"
    | "/honorarios"
    | "/ajustes";
  label: string;
  icon: LucideIcon;
}

const PERSONS_NAV: NavItem = { to: "/personas", label: "Personas", icon: Users };
const FEES_NAV: NavItem = { to: "/honorarios", label: "Honorarios", icon: Calculator };
const ASSISTANT_NAV: NavItem = { to: "/asistente", label: "Asistente IA", icon: Sparkles };

/** Main sections, in the order of the sidebar (icons from DESIGN.md). */
export const MAIN_NAV: NavItem[] = [
  { to: "/", label: "Agenda", icon: Calendar },
  { to: "/causas", label: "Causas", icon: Folder },
  { to: "/plazos", label: "Plazos", icon: Hourglass },
  { to: "/tareas", label: "Tareas", icon: ListChecks },
  { to: "/novedades", label: "Novedades", icon: Newspaper },
  ASSISTANT_NAV,
  PERSONS_NAV,
  FEES_NAV,
];

/** Sections the phone reaches from the account menu instead of the bottom nav. */
export const MENU_NAV: NavItem[] = [ASSISTANT_NAV, PERSONS_NAV, FEES_NAV];

/**
 * The phone's bottom nav: five items are what fits from 360 px (ADR-0037), so Personas (still a
 * placeholder screen, ADR-0039) and Honorarios (a tool, not a daily section; T50) move to the
 * account menu there, and so does the optional AI assistant (ADR-0051).
 */
export const BOTTOM_NAV: NavItem[] = MAIN_NAV.filter((item) => !MENU_NAV.includes(item));

/** Shown apart from the main sections: in the sidebar footer and in the mobile user menu. */
export const SETTINGS_NAV: NavItem = { to: "/ajustes", label: "Ajustes", icon: Settings };
