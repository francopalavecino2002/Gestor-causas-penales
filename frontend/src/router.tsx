import type { QueryClient } from "@tanstack/react-query";
import {
  createRootRouteWithContext,
  createRoute,
  createRouter,
  lazyRouteComponent,
  Outlet,
  redirect,
  type RouterHistory,
} from "@tanstack/react-router";
import { AppShell } from "@/components/shell/app-shell";
import { parseAgendaSearch } from "@/features/agenda/agenda-search";
import { CaseDetailPage } from "@/features/cases/case-detail-page";
import { CaseListPage } from "@/features/cases/case-list-page";
import { isCaseId, parseCaseListSearch } from "@/features/cases/case-search";
import { CaseNotFound } from "@/features/cases/case-states";
import { DeadlinesPage } from "@/features/deadlines/deadlines-page";
import { parseDeadlineSearch } from "@/features/deadlines/deadline-search";
import { LoginPage, type LoginSearch } from "@/features/auth/login-page";
import { meQueryOptions } from "@/features/auth/me-query";
import {
  LOGIN_PATH,
  loginSearchFor,
  parseLoginNotice,
  RECOVER_PASSWORD_PATH,
  RESET_PASSWORD_PATH,
  SIGNUP_PATH,
  VERIFY_EMAIL_PATH,
} from "@/features/auth/redirect";
import {
  RecoverPasswordPage,
  type RecoverPasswordSearch,
} from "@/features/password-reset/recover-password-page";
import { ResetPasswordPage } from "@/features/password-reset/reset-password-page";
import { useLinkTokenFromFragment } from "@/features/password-reset/reset-token";
import { SignupPage } from "@/features/signup/signup-page";
import { VerifyEmailPage } from "@/features/signup/verify-email-page";
import { FeesPage } from "@/features/fees/fees-page";
import { JusValuesSection } from "@/features/fees/jus-values-section";
import { ImportPage } from "@/features/imports/import-page";
import { NewsPage } from "@/features/news/news-page";
import { PersonDetailPage } from "@/features/persons/person-detail-page";
import { isPersonId, parsePersonListSearch } from "@/features/persons/person-search";
import { PersonNotFound } from "@/features/persons/person-states";
import { PersonsPage } from "@/features/persons/persons-page";
import { PUBLIC_CALCULATOR_PATH } from "@/features/public-deadlines/public-deadline-format";
import { PublicDeadlinePage } from "@/features/public-deadlines/public-deadline-page";
import { AiAssistSection } from "@/features/ai-assist/ai-assist-section";
import { AssistantPage } from "@/features/ai-assist/assistant-page";
import { CalendarFeedSection } from "@/features/calendar-feed/calendar-feed-section";
import { CatalogsSection } from "@/features/settings/catalogs-section";
import { CustomFieldsSection } from "@/features/settings/custom-fields-section";
import { DeadlineRulesSection } from "@/features/settings/deadline-rules-section";
import { PracticeAreasSection } from "@/features/settings/practice-areas-section";
import { SettingsHomePage } from "@/features/settings/settings-layout";
import { parseCatalogSearch, parseFieldSearch } from "@/features/settings/settings-search";
import { UsersSection } from "@/features/settings/users-section";
import { parseTaskSearch } from "@/features/tasks/task-search";
import { TasksPage } from "@/features/tasks/tasks-page";
import { HomePage } from "@/pages/home-page";
import { NotFoundPage } from "@/pages/not-found-page";
import { SessionErrorPage } from "@/pages/session-error-page";

export interface RouterContext {
  queryClient: QueryClient;
}

// Code-based route tree: small and explicit while the app has a handful of screens.
const rootRoute = createRootRouteWithContext<RouterContext>()({
  component: Outlet,
  notFoundComponent: NotFoundPage,
});

function optionalString(value: unknown): string | undefined {
  return typeof value === "string" && value.length > 0 ? value : undefined;
}

/** Public. Signed-in users go straight to the agenda. */
const loginRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: LOGIN_PATH,
  validateSearch: (search: Record<string, unknown>): LoginSearch => ({
    redirect: optionalString(search.redirect),
    estudio: optionalString(search.estudio),
    aviso: parseLoginNotice(search.aviso),
  }),
  beforeLoad: async ({ context }) => {
    const me = await context.queryClient.ensureQueryData(meQueryOptions);
    if (me) throw redirect({ to: "/" });
  },
  errorComponent: ({ error }) => <SessionErrorPage error={error} />,
  component: function LoginRoute() {
    const search = loginRoute.useSearch();
    return <LoginPage {...search} />;
  },
});

/** Public: asks for a password reset link by email (T71). Signed-in users go to the agenda. */
const recoverPasswordRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: RECOVER_PASSWORD_PATH,
  validateSearch: (search: Record<string, unknown>): RecoverPasswordSearch => ({
    estudio: optionalString(search.estudio),
  }),
  beforeLoad: async ({ context }) => {
    const me = await context.queryClient.ensureQueryData(meQueryOptions);
    if (me) throw redirect({ to: "/" });
  },
  errorComponent: ({ error }) => <SessionErrorPage error={error} />,
  component: function RecoverPasswordRoute() {
    const search = recoverPasswordRoute.useSearch();
    return <RecoverPasswordPage {...search} />;
  },
});

/**
 * Public: where the emailed link lands (T71). No session check: the link is for whoever owns the
 * mailbox, and a confirmed reset closes every session of that user anyway.
 */
const resetPasswordRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: RESET_PASSWORD_PATH,
  validateSearch: (search: Record<string, unknown>): RecoverPasswordSearch => ({
    estudio: optionalString(search.estudio),
  }),
  component: function ResetPasswordRoute() {
    const search = resetPasswordRoute.useSearch();
    const token = useLinkTokenFromFragment();
    return <ResetPasswordPage estudio={search.estudio} token={token} />;
  },
});

/** Public: "Probá gratis", a new firm signs up by itself (T72). Signed-in users go to the agenda. */
const signupRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: SIGNUP_PATH,
  beforeLoad: async ({ context }) => {
    const me = await context.queryClient.ensureQueryData(meQueryOptions);
    if (me) throw redirect({ to: "/" });
  },
  errorComponent: ({ error }) => <SessionErrorPage error={error} />,
  component: SignupPage,
});

/**
 * Public: where the sign-up's email link lands (T72). No session check, like the reset link: it
 * is for whoever owns the mailbox, maybe on another device.
 */
const verifyEmailRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: VERIFY_EMAIL_PATH,
  validateSearch: (search: Record<string, unknown>): RecoverPasswordSearch => ({
    estudio: optionalString(search.estudio),
  }),
  component: function VerifyEmailRoute() {
    const search = verifyEmailRoute.useSearch();
    const token = useLinkTokenFromFragment();
    return <VerifyEmailPage estudio={search.estudio} token={token} />;
  },
});

/** Public style guide (ADR-0021). Loaded on demand: users never need it. */
const designSystemRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: "/design-system",
  component: lazyRouteComponent(() => import("@/pages/design-system-page"), "DesignSystemPage"),
});

/**
 * Public deadline calculator (T51, ADR-0041): no session check at all, so it works the same for an
 * anonymous visitor and for a signed-in member. It never asks for /me.
 */
const publicCalculatorRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: PUBLIC_CALCULATOR_PATH,
  component: PublicDeadlinePage,
});

/** Every signed-in screen lives under this layout; anonymous visitors go to the login. */
const appRoute = createRoute({
  getParentRoute: () => rootRoute,
  id: "app",
  beforeLoad: async ({ context, location }) => {
    const me = await context.queryClient.ensureQueryData(meQueryOptions);
    if (!me) {
      throw redirect({ to: LOGIN_PATH, search: loginSearchFor(location.href) });
    }
  },
  errorComponent: ({ error }) => <SessionErrorPage error={error} />,
  component: AppShell,
});

/** Home: the hearing agenda. `?vista`, `?fecha` and `?abogado` keep the view linkable (T22). */
const agendaRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/",
  validateSearch: parseAgendaSearch,
  component: HomePage,
});

/** Case list. `?q`, `?pagina` and `?archivadas` keep a search linkable (T23). */
const casesRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/causas",
  validateSearch: parseCaseListSearch,
  component: function CasesRoute() {
    const search = casesRoute.useSearch();
    return <CaseListPage search={search} />;
  },
});

/** Case detail, read only (ADR-0024). An id that cannot be a case is not found without asking. */
const caseRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/causas/$caseId",
  component: function CaseRoute() {
    const { caseId } = caseRoute.useParams();
    return isCaseId(caseId) ? <CaseDetailPage key={caseId} caseId={caseId} /> : <CaseNotFound />;
  },
});

/** Deadlines that need attention (ADR-0025). `?dias` and `?detenidos` keep the view linkable (T24). */
const deadlinesRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/plazos",
  validateSearch: parseDeadlineSearch,
  component: function DeadlinesRoute() {
    const search = deadlinesRoute.useSearch();
    return <DeadlinesPage search={search} />;
  },
});

/** Tasks per responsible (T47). `?persona` and `?hechas` keep the view linkable. */
const tasksRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/tareas",
  validateSearch: parseTaskSearch,
  component: function TasksRoute() {
    const search = tasksRoute.useSearch();
    return <TasksPage search={search} />;
  },
});

/** The AI assistant's chat (ADR-0051). `?causa` keeps the conversation about one case linkable. */
const assistantRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/asistente",
  validateSearch: (search: Record<string, unknown>): { causa?: string } =>
    typeof search.causa === "string" && isCaseId(search.causa) ? { causa: search.causa } : {},
  component: function AssistantRoute() {
    const { causa } = assistantRoute.useSearch();
    return <AssistantPage key={causa ?? "todo"} caseId={causa} />;
  },
});

/** The firm's news wall (T49, ADR-0039). */
const newsRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/novedades",
  component: NewsPage,
});

/** Persons of the firm (T60). `?q`, `?pagina` and `?archivadas` keep a search linkable. */
const personsRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/personas",
  validateSearch: parsePersonListSearch,
  component: function PersonsRoute() {
    const search = personsRoute.useSearch();
    return <PersonsPage search={search} />;
  },
});

/** A person's detail: their cases and roles, data and client record. */
const personRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/personas/$personId",
  component: function PersonRoute() {
    const { personId } = personRoute.useParams();
    return isPersonId(personId) ? (
      <PersonDetailPage key={personId} personId={personId} />
    ) : (
      <PersonNotFound />
    );
  },
});

/** Settings index and its sections (ADR-0026). Every member reads; only the owner changes. */
const settingsRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/ajustes",
  component: SettingsHomePage,
});

/** `?catalogo` keeps the chosen catalog linkable. */
const settingsCatalogsRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/ajustes/catalogos",
  validateSearch: parseCatalogSearch,
  component: function SettingsCatalogsRoute() {
    const search = settingsCatalogsRoute.useSearch();
    return <CatalogsSection search={search} />;
  },
});

/** `?para=imputados` switches from the cases' fields to the defendants'. */
const settingsFieldsRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/ajustes/campos",
  validateSearch: parseFieldSearch,
  component: function SettingsFieldsRoute() {
    const search = settingsFieldsRoute.useSearch();
    return <CustomFieldsSection search={search} />;
  },
});

/** The practice areas the firm works in (ADR-0032). */
const settingsAreasRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/ajustes/fueros",
  component: PracticeAreasSection,
});

const settingsRulesRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/ajustes/plazos",
  component: DeadlineRulesSection,
});

const settingsAiRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/ajustes/ia",
  component: AiAssistSection,
});

const settingsUsersRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/ajustes/usuarios",
  component: UsersSection,
});

/** The member's private calendar link (ADR-0034): every role manages their own. */
const settingsCalendarRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/ajustes/calendario",
  component: CalendarFeedSection,
});

/** The firm's JUS values (ADR-0040): the owner and lawyers change them, everyone reads. */
const settingsJusRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/ajustes/jus",
  component: JusValuesSection,
});

/** Fees calculator in JUS (T50, ADR-0040). Stateless: nothing is stored. */
const feesRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/honorarios",
  component: FeesPage,
});

/** Import wizard (ADR-0027): reached from Ajustes and from the empty case list. */
const importRoute = createRoute({
  getParentRoute: () => appRoute,
  path: "/importar",
  component: ImportPage,
});

const routeTree = rootRoute.addChildren([
  loginRoute,
  recoverPasswordRoute,
  resetPasswordRoute,
  signupRoute,
  verifyEmailRoute,
  designSystemRoute,
  publicCalculatorRoute,
  appRoute.addChildren([
    agendaRoute,
    casesRoute,
    caseRoute,
    deadlinesRoute,
    tasksRoute,
    newsRoute,
    assistantRoute,
    personsRoute,
    personRoute,
    feesRoute,
    settingsRoute,
    settingsAreasRoute,
    settingsCatalogsRoute,
    settingsFieldsRoute,
    settingsRulesRoute,
    settingsAiRoute,
    settingsUsersRoute,
    settingsCalendarRoute,
    settingsJusRoute,
    importRoute,
  ]),
]);

/** Builds the router; tests pass a memory history, the app uses the browser one. */
export function createAppRouter(options: { queryClient: QueryClient; history?: RouterHistory }) {
  return createRouter({
    routeTree,
    history: options.history,
    context: { queryClient: options.queryClient },
  });
}

export type AppRouter = ReturnType<typeof createAppRouter>;

declare module "@tanstack/react-router" {
  interface Register {
    router: AppRouter;
  }
}
