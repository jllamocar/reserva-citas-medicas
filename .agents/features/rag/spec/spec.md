# Drug RAG — Consulta de Medicamentos

| | |
| --- | --- |
| **Status** | Implemented — build verified, not exercised at runtime (Markdown rendering deferred, see Part 2) |
| **Date** | 2026-11-23 |
| **Scope** | `mediapp-frontend` only |
| **Affects** | new `DrugRag` screen, new `RagService`, `pages.routes.ts`, `layout.component.html` |
| **Reference** | `RAGController.ragPDF` (backend, read-only), `src/main/resources/pdfs/farmacologia.pdf`|

> Part 1 is the specification. Part 2 records what was implemented and verified.

---

# Part 1 — Specification

## Problem

The backend already answers medication questions out of a book. `RAGController` reads
`classpath:/pdf/farmacologia.pdf` — *Farmacología Médica: Teoría y Conceptos*, ~299 pages — one chunk per
page into the pgvector store, retrieves the two chunks closest to the question, and asks `gpt-4o-mini` to
answer with them. It is published as `GET /v1/rag`.

Nothing in the application reaches that endpoint. The only agent surface in the frontend is the
**MediBot - Agent** widget, wired to `/v1/agents/ask-medical-bot` — the agent with `ConsultTool` / `ExamTool` /
`MedicTool` over the MediApp database, which knows nothing about pharmacology. A user who wants the
indications or the adverse effects of a medication has nowhere to ask, and the whole RAG branch of the
backend is unreachable from the browser.

## Goal

A dedicated screen — **Consulta de Medicamentos** — under `/pages`, where the user types a medication name,
presses a button, and reads what the book says about it. One field in, one rendered answer out.

## Scope

In scope:

* A new route `/pages/drug-rag` with its component, store and styles.
* A new `RagService` for `/v1/rag`.
* A static entry in the sidenav so the screen is reachable without typing the URL.
* Rendering of the answer text.
* Loading, empty, error and retry states for a call that is very slow by construction.

Out of scope:

* **Any backend change.** `RAGController`
  read to write this spec and are left exactly as they are. In particular, the re-ingestion described under
  **Known Limitations** is not fixed here, however tempting.
* `GET /v1/rag/embedding`. It returns a raw embedding vector — a teaching endpoint with nothing to render.
* Touching the **MediBot - Agent** widget, `AgentService`, or any existing store.
* Persisting the queries or the answers, in the browser or in the database.

## Decisions

**The endpoint is used exactly as it stands: `GET /v1/rag?message=...`, one `String` in, one `String` out.**
No new parameter, no `POST` variant, no request DTO. This is the constraint the whole spec is written around,
and it is what makes the feature a frontend-only change.

**The response is `text/plain`, so `responseType: 'text'` is mandatory.**
`ragPDF` returns `ResponseEntity<String>`, which Spring writes through `StringHttpMessageConverter` as
`text/plain` — a bare string, not `{"content": "..."}`. This is the single most likely way to get this feature
wrong, because the sibling endpoint `/v1/agents/ask-medical-mcp` *does* return the `BotResponse` record and
the existing `AgentService` reads it as JSON. Calling `http.get<string>(url)` here parses the body as JSON,
fails on the first non-JSON character, and surfaces as a generic snackbar error that looks like a backend
outage. The call must be `this.http.get(this.url, { params, responseType: 'text' })`, and the return type is
`Observable<string>`.

Consequences: **`BotResponse` is not used** by this feature, and there is no `content` field to read. The
`body?.error === true` check inside `serverErrorInterceptor` reads a property off a string, gets `undefined`,
and passes — no interaction there.

**This is a search screen, not a chat.**
`/v1/rag` carries no conversation id and `RAGController` holds no `ChatMemory`. Every call starts from an
empty context, so a follow-up like "¿y su dosis en niños?" cannot resolve. A transcript UI would promise a
memory that does not exist. One field, one answer, which is exactly what the backend delivers.

**The frontend composes the question, and it composes it *short*.**
This is the decision that changed the most when the endpoint changed. `message` is used **twice** by the
backend: as the `similaritySearch` query that picks the two page-chunks, and as the question inside the
`PromptTemplate`. A long, boilerplate-heavy prompt — "preséntala en español, en Markdown, con estas
secciones…" — is a *worse embedding*: the retrieval is then dominated by instruction text that matches
nothing in a pharmacology textbook, and the two chunks that come back are close to noise. So the store wraps
the term in one short, content-bearing line and nothing more:

```
<término>: indicaciones, mecanismo de acción, dosis, contraindicaciones y efectos adversos.
```

Every word in it is vocabulary the book actually uses, so it pulls the embedding toward the right pages
instead of away from them. Output formatting is not requested at all — `RAGController` already appends
`Responde en español` as the `{format}` slot, and adding format instructions would only pollute the query
vector further.

**Braces are stripped from the term before it is sent.**
The backend interpolates `message` into `new PromptTemplate("Response esta pregunta {message} …")`. A `{` or
`}` arriving from the field lands inside a template that is about to be rendered with `{}` as its delimiters.
Rather than depend on how Spring AI 2.0 handles that, the store replaces both characters with a space. It
costs one `replace` and removes a whole class of `500`s that would be very confusing to debug from the
browser.

**The query goes through a subscription with `finalize`, not through `httpResource`.**
Two reasons, and the first one is the one that matters:

* `serverErrorInterceptor` turns any failure into a snackbar and `EMPTY`. A subscriber gets neither `next`
  nor `error`, only `complete` — the exact trap documented in the MediBot spec — and `MediBotAgentStore`
  already has the working shape for it. Handing that stream to a resource means relying on how `httpResource`
  reports a request that completes without ever emitting, which is neither obvious nor established anywhere
  in this project.
* A resource is keyed by its URL. Pressing **Consultar** twice on the same medication would not re-fetch, so
  the retry button and a deliberate re-query would both do nothing visible.

`SearchStore.searchDates` stays the precedent for the resource branch and `SearchStore.searchByOthers` for
this one. `$loading` is cleared in `finalize` and **never** in an `error` callback: cleared in `error`, it
stays `true` forever and the screen freezes under its progress bar.

**The store is screen-scoped — `@Service({ autoProvided: false })` plus a `providers` entry.**
This is the project convention (`ExamStore`, `PatientStore`, `ReportStore`) and here it is also the right
behavior: leaving the screen forgets the term and the answer, and coming back starts clean.
`MediBotAgentStore` is root-provided for the opposite reason — the widget outlives every screen. Do not copy
that decision here.

**A new `RagService`, not a method on `AgentService`.**
`/v1/rag` is a different controller with a different contract: different base path, plain text instead of the
`BotResponse` record. `AgentService.url` is `${environment.HOST}/v1/agents` and would have to be bypassed for
this one call. A four-line service keeps each base path with its own class, and leaves the file the MediBot
widget depends on untouched. Like `AgentService`, it does not extend `GenericService`: there is no CRUD
resource behind `/v1/rag`.

**The answer is rendered through `marked`, even though it is plain text.**
`ragPDF` returns whatever the model wrote. `gpt-4o-mini` habitually answers with `**bold**` labels and `-`
lists even when nothing asked it to, and printed raw those become visible asterisks and hyphens. `marked`
turns them into HTML and passes genuinely plain prose through as paragraphs, so it is correct either way and
`marked` is already a dependency. The rendering helper is duplicated from `MediBotAgentComponent` rather than
extracted into a shared pipe: extracting it means editing a widget that works, for four lines. Noted as a
follow-up, not done here.

Two details are not optional, and they are the same two the widget hit:

* The rendered HTML carries no `_ngcontent` attribute, so emulated encapsulation never matches it. Rules for
  the answer body must be written as `.markdown ::ng-deep p { … }`. Without `::ng-deep` they are silently
  dropped.
* `marked` does not set `target` on links. Post-process the rendered string with
  `replace(/<a /g, '<a target="_blank" rel="noopener" ')` so a link does not navigate the application away.

**No `@angular/forms`.**
One text field, one button. A signal plus `(input)` and `(keydown.enter)` covers it, the same way the widget
footer does. Pulling in `ReactiveFormsModule` and a `src/app/forms/*.form.ts` file for a single control adds a
layer with nothing in it.

**The sidenav entry is static, written in `layout.component.html`.**
The menu is data: `LayoutComponent` renders whatever `POST /v1/menus/user` returns, and that comes from the
`menu` table. Making the item appear through the API means inserting a row and its role mapping — a change to
the backend's database, out of scope by the terms of this feature. A hardcoded button below the `@for` loop
keeps the change inside the frontend. `certGuard` currently returns `true` unconditionally, so either way the
route is reachable.

**The route is eager, like every other route in `pages.routes.ts`.**
`pagesRoutes` imports its components at the top of the file. A lazy `loadComponent` here would be the only one
and would make the file read as two conventions.

**The screen is built around the fact that this endpoint is slow.**
Every request re-reads all ~299 pages of the PDF and re-embeds them before the search even starts — see
**Known Limitations**. Thirty seconds to several minutes is the normal range, not the pathological one. So:
the progress bar is accompanied by `Analizando el documento de farmacología, esto puede tardar…`, the button
is disabled for the whole flight, and a second query cannot be started on top of the first. A bare spinner
here reads as a hang, and a user who can click **Consultar** four times has queued four full re-ingestions.

Note also that `serverErrorInterceptor` retries every `GET` `environment.RETRY` times: one failing query is up
to three full ingest-and-answer cycles, which is why a backend that is down takes minutes to surface an error.

**The example chips name drugs that are actually in the book.**
`Aspirina`, `Amoxicilina`, `Morfina`, `Digoxina` — all four appear in `farmacologia.pdf` (aspirina ~20 times,
morfina ~10, penicilina ~8, amoxicilina and digoxina ~5 each). `Metformina` and `Omeprazol`, the obvious
choices, appear **zero** times: a first click on one of those returns "no encuentro esa información" and the
screen looks broken on first contact. The chips exist to make the first click succeed.

**The answer carries a disclaimer naming the source.**
`Respuesta generada sobre "Farmacología Médica: Teoría y Conceptos". No sustituye la indicación de un
profesional de la salud.` It is part of the component template, not something the model is asked to produce,
so a bad generation cannot omit it. Naming the book matters: the user must not read this as a drug database.

## Data Flow

```
   /pages/drug-rag
          |
          v
   [ Medicamento: aspirina ]  --(Consultar / Enter)--> DrugRagStore.search(term)
          |
          |  term -> "aspirina: indicaciones, mecanismo de accion, dosis, ..."
          v
   RagService.ask(message)
          |
   GET /v1/rag?message=...
          |                        (http.get, responseType 'text')
          v
   RAGController.ragPDF
          |          
          +--> vectorStore.similaritySearch(query = message, topK = 2)
          +--> PromptTemplate("Response esta pregunta {message} con la siguiente
          |                    informacion: {information}. {format}")
          +--> openAiChatModel.call(prompt)
          v
   "texto plano de la respuesta"  --> marked --> [innerHTML] --> answer card
```

## Contract

```
GET /v1/rag?message=... -> 200 OK + text/plain
```

| Param | Type | Required | Description |
| --- | --- | --- | --- |
| `message` | `String` | yes | The composed question, URL-encoded. Used both as the vector query and as the question |

Response body: the answer, as a bare string. No JSON, no envelope, no `content` field.

* No request body, no headers beyond the ones the interceptors already add.
* "No encuentro esa información en el documento" comes back as a normal `200`. It is an answer, not an error,
  and must render as one.
* A missing `message` is a `400` — it is a plain `@RequestParam` with no default. The screen never sends one:
  empty input is not submitted.
* A failure of OpenAI, of the embedding call, or of the pgvector connection surfaces as `500`; the interceptor
  shows the snackbar and returns `EMPTY`. See the `finalize` decision.
* A `200` with an empty or whitespace-only body is treated as a failure and takes the error state.
* The message travels in the query string. The term is capped at 80 characters client-side, which keeps the
  composed message near 150 — far from any URI limit.

## Expected Files

Frontend only:

* `services/rag.service.ts` — `RagService`, one method, `responseType: 'text'`.
* `stores/drug-rag.store.ts` — `DrugRagStore`, `@Service({ autoProvided: false })`.
* `pages/drug-rag/drug-rag.component.{ts,html,css}` — the screen.
* `pages/pages.routes.ts` — `{ path: 'drug-rag', component: DrugRagComponent }`.
* `pages/layout/layout.component.html` — static sidenav entry, icon `medication`, label `Medicamentos`.

Reused as they are: the three interceptors, `marked`. No new npm dependency. No new model file — the response
is a string and the term is a signal, neither is a domain entity.

Names stay on one family: folder `drug-rag`, files `drug-rag.*`, class `DrugRagComponent`, store
`DrugRagStore`, route `drug-rag`.

Backend files are read-only for this feature: `RAGController`

## Frontend Behavior

**Service.**

```ts
//RAGController.ragPDF devuelve ResponseEntity<String>: text/plain, no JSON
ask(message: string) {
  const params = new HttpParams().set('message', message);

  return this.http.get(this.url, { params, responseType: 'text' });
}
```

**Store.** `DrugRagStore` exposes:

* `$term` — the medication the current answer belongs to; drives the result header.
* `$answer` — the raw answer text, or `''` while there is nothing to show.
* `$loading` — a query is in flight.
* `$error` — the last query failed or came back empty.
* `$history` — the last five distinct terms queried in this visit, most recent first, in memory only.
* `$hasResult`, `$isIdle` — which of the four regions the result area shows.
* `search(term)` — sanitizes (strip braces, collapse whitespace, trim, cap at 80), ignores empty input and
  ignores a call made while `$loading()`, pushes the term into the history, clears the previous answer and
  error, and asks.
* `retry()` — re-runs the last term. It must not clear the history or re-push it.
* `clear()` — resets term, answer and error. The history survives.

`ask` sets `$loading`, tracks an `answered` flag, and in `finalize` clears `$loading` and raises `$error` when
nothing arrived — the shape already proven in `MediBotAgentStore.ask`.

Clearing the previous answer before a new query is deliberate: leaving the old text on screen under a
progress bar makes it look like the answer for the new term.

**Screen.** A single-column card layout, max width around `900px`, centered:

* *Header* — `mat-toolbar` titled **Consulta de Medicamentos**, with the subtitle
  `Respuestas basadas en el libro de farmacología cargado en el servidor.`
* *Search row* — a `mat-form-field` labelled `Medicamento`, placeholder `Ej. aspirina`, prefix icon
  `medication`, `maxlength` 80; a raised **Consultar** button with the `search` icon, disabled while
  `$loading()` or while the field is empty or whitespace; a **Limpiar** button shown once there is a result or
  an error. **Enter** in the field runs the same search.
* *Example chips* — shown only in the idle state: `Aspirina`, `Amoxicilina`, `Morfina`, `Digoxina`. Clicking
  one fills the field and searches.
* *History chips* — `$history`, shown once it holds more than nothing, above the result. Clicking re-queries.
* *Loading* — `mat-progress-bar mode="indeterminate"` plus the `Analizando el documento de farmacología…`
  line, replacing the result area.
* *Result* — a card headed with the queried term, the rendered answer in a `.markdown` container, and the
  fixed disclaimer underneath.
* *Error* — an inline panel in the warn color, text `No pudimos obtener la información en este momento.`, and
  a **Reintentar** button bound to `retry()`. The snackbar raised by the interceptor is complementary, not a
  substitute: it disappears after five seconds and leaves an empty screen behind.
* *Idle* — an empty state with the `medication` icon and
  `Escribe el nombre de un medicamento para comenzar.`

**Markdown.** A `computed` maps `$answer()` through `marked.parse(text, { async: false })` and the result is
bound with `[innerHTML]`. The mapping happens once per answer, not once per change detection cycle.

**Accessibility.** The field has a real `mat-label`, the result region is `aria-live="polite"` so the answer is
announced when it lands, the progress bar carries an `aria-label`, and the error panel is reachable by
keyboard with the retry button in the tab order.

**style.** 
 Angular Material components only; no third-party UI.

## Acceptance Criteria

* [ ] `/pages/drug-rag` renders with the idle state and no request has left the browser.
* [ ] The item **Medicamentos** appears in the sidenav and navigates to the screen.
* [ ] Typing `aspirina` and pressing **Consultar** issues exactly one `GET /v1/rag?message=…`, with the short
      composed question as `message` and no other query parameter.
* [ ] The request is sent with `responseType: 'text'`; the answer renders instead of failing with a JSON
      parse error.
* [ ] Pressing **Enter** in the field does the same as the button.
* [ ] While waiting, the progress bar and its explanatory line are visible and the button is disabled; both
      clear when the answer arrives. A second query cannot be started meanwhile.
* [ ] The answer renders as HTML — paragraphs, and bold and lists when the model emits them — with no raw `*`
      or `#` on screen.
* [ ] The disclaimer naming the book is present under every answer.
* [ ] Querying a term the book does not cover (`metformina`) shows the model's "no encuentro" answer as a
      normal result, not as the error panel.
* [ ] A term containing `{` or `}` does not produce a `500`.
* [ ] With the backend stopped, the query ends in the error panel with a working **Reintentar**, and the
      screen never stays stuck under the progress bar.
* [ ] A second query replaces the first answer; the old text is not visible while the new one loads.
* [ ] The history chips list the previous terms and re-query when clicked.
* [ ] Leaving the screen and coming back shows the idle state — the store is screen-scoped.
* [ ] Empty or whitespace-only input sends nothing.
* [ ] The medication field does not accept more than 80 characters.
* [ ] The **MediBot - Agent** widget still works, still calls `/ask-medical-bot`, and its files are unchanged.
* [x] No file under `mediapp-backend/` is modified.
* [x] Frontend builds.

## Prerequisites

* The backend runs on `http://localhost:8080` with a valid `spring.ai.openai.api-key`, and the frontend on
  `http://localhost:4200` — the origin hardcoded in `CORS.java`.
* PostgreSQL is reachable with the `vector` extension available. `spring.ai.vectorstore.pgvector` is
  configured with `initialize-schema: true`, `dimensions: 1536` and HNSW, so the store creates its own table
  on first use; without the extension the backend fails at startup, before this feature is involved.
* `mcp/medical-mcp/build/index.js` exists. That has nothing to do with this feature, but
  `MCPClientRegistry.getRequired("medical-mcp")` throws at startup if it is missing and the backend never
  boots, so the screen would show an error that is not its own.

---
# Part 2 — Implementation and Verification

## What was implemented (2026-11-23)

An earlier version of this Part 2 (dated 2026-11-18) described files that did not exist in the codebase. The feature
was implemented from scratch on 2026-11-23, and this section replaces that record.

Frontend only (`mediapp-frontend/src/app/`):

| File | Change |
| --- | --- |
| `services/rag.service.ts` | **New.** `RagService` (`@Service()`, like `MedibotService`), `url = ${environment.HOST}/v1/rag`, one method `ask(message)` → `http.get(url, { params, responseType: 'text' })` (`Observable<string>`). Does not extend `GenericService`. |
| `store/drug-rag.store.ts` | **New.** `DrugRagStore`, `@Service({ autoProvided: false })`. Signals `$term`, `$answer`, `$loading`, `$error`, `$history`; computed `$hasResult`, `$isIdle`; methods `search`, `retry`, `clear`. Private `ask` uses subscribe + `finalize` + an `answered` flag. `$loading` is cleared only in `finalize`, and a `200` with an empty or whitespace-only body leaves `answered = false`, so `$error` is raised. An empty `error` callback avoids an unhandled error if one ever gets past the interceptor. `sanitize` replaces `{`/`}` with a space, collapses whitespace, trims and caps at 80. `compose` builds `<term>: indicaciones, mecanismo de acción, dosis, contraindicaciones y efectos adversos.` Exports `MAX_TERM_LENGTH = 80`. |
| `pages/drug-rag/drug-rag.component.{ts,html,css}` | **New.** `DrugRagComponent`, `providers: [DrugRagStore]`. The header is a `mat-toolbar` with a subtitle. The search field is a `mat-form-field` (label `Medicamento`, placeholder `Ej. aspirina`, prefix icon `medication`, `maxLength` 80, counter hint) driven by a `$draft` signal with `(input)` and `(keydown.enter)`. A raised **Consultar** button (`search` icon) is disabled while loading or while the field is blank. **Limpiar** is shown when there is a result or an error. Example buttons (`Aspirina`, `Amoxicilina`, `Morfina`, `Digoxina`) appear only in the idle state, and history buttons appear when `$history` is non-empty. The result region is `aria-live="polite"` with four states: loading (`mat-progress-bar` with `aria-label` and the explanatory line), error (panel in `--mat-sys-error-container` colors with `role="alert"` and **Reintentar**), result (`mat-card` headed by the term, the answer and the fixed disclaimer), and idle. |
| `pages/pages.routes.ts` | Eager import and `{ path: 'drug-rag', component: DrugRagComponent }`. |
| `pages/layout/layout.component.html` | Static sidenav button `routerLink="/pages/drug-rag"`, icon `medication`, label `Medicamentos`, after **Report**, in the same style as the other entries. |

Not touched: `MedibotComponent`, `MedibotStore`, `MedibotService`, the interceptor, every other store, and every
file under `mediapp-backend/`. There is no new npm dependency, no `@angular/forms` and no new model file.

## Verification

Verified by build (2026-11-23):

* **Frontend:** `npm run build` succeeded with "Application bundle generation complete". It showed only the two existing budget warnings: the initial bundle is 599.66 kB against a 500 kB budget, and `consult-design.component.css` is 7.44 kB against a 4 kB budget. There was no warning for the new component.
* **Backend:** `.\mvnw.cmd clean package -DskipTests` could not run `clean`, because a running process (probably the IDE or a running backend) holds `target/classes/prompts/main-agent.md`. `.\mvnw.cmd package -DskipTests` (without `clean`) gave **BUILD SUCCESS**. `JAVA_HOME` was not set in the shell, so it was pointed at `~/.jdks/corretto-25.0.4.1`. No backend file was edited, and `RAGController` was only read.

Not exercised at runtime: this session had no browser, no running backend, no PostgreSQL/pgvector and no OpenAI
key. Every acceptance criterion that depends on a request, a rendered screen or user interaction is therefore still
open, even where the code is written to satisfy it.

## Deviations from Part 1

* **No `marked` and no Markdown rendering.** `marked` is **not** a dependency of `mediapp-frontend` (it is in neither `package.json` nor `node_modules`), and no existing component uses it. The widget that exists is `MedibotComponent` (`/v1/medibot`), not a "MediBot - Agent" with `AgentService`. To keep "no new npm dependency", the answer is rendered as plain text through interpolation with `white-space: pre-line`. Interpolation is safe and needs no `[innerHTML]`. Consequence: if the model emits `**bold**` or `- ` lists, those characters are visible. The acceptance criterion about "no raw `*` or `#`" is therefore **not met by design** until `marked` is added (see Follow-ups).
* **Reference pattern.** `MedibotStore` uses `defaultIfEmpty(null)` + `next`/`error`, not `finalize`. This store follows Part 1 (`finalize` + an `answered` flag), which handles the `EMPTY` returned by `serverErrorInterceptor` the same way.
* **Folder name:** the project uses `store/`, not `stores/`. The store lives at `store/drug-rag.store.ts`.
* **Sidenav:** `layout.component.html` has no `@for` over `/v1/menus/user`. All entries are static buttons, and the new entry was added after **Report**.
* **Chips:** the example and history "chips" are `mat-stroked-button`s with rounded corners inside a `role="group"` container with an `aria-label`. They are not `mat-chip`, because plain `mat-chip` in a `mat-chip-set` has no button semantics. Native buttons are keyboard-operable without extra handlers. History buttons are disabled while loading.
* **History dedupe** is case-insensitive: `Aspirina` and `aspirina` are one entry, and the newest spelling wins.
* `clear()` does nothing while a query is in flight (the **Limpiar** button is not rendered then anyway), so a late answer cannot repopulate a cleared screen.
* **`RAGController` as it actually is** differs from the description in Part 1. This has no impact on the frontend contract, which is still `GET /v1/rag?message=…` → `text/plain`.
  * The template is `"Responde esta pregunta {message} no la siguente inormación: {information}"`. It has no `{format}` slot, no `Responde en español` suffix, and typos that are left untouched because the backend is read-only here.
  * `ragPDF` does **not** re-ingest the PDF per request. Ingestion is a separate `GET /v1/rag/ingest` (10 pages per document, 800-token chunks), which the UI does not call. `ragPDF` only runs `similaritySearch(topK = 2)` and one chat call. The loading UX is kept anyway, because it is still an embedding call plus an LLM round trip, multiplied by the interceptor's GET retries. **`/v1/rag/ingest` must have been called once** against the pgvector store before this screen can return useful answers, and calling it again adds duplicate chunks.

## Follow-ups

* Add `marked` (with link post-processing to `target="_blank" rel="noopener"` and `.markdown ::ng-deep` rules) to render the answer as HTML, as Part 1 intended.
* Backend (out of scope here): document or automate the one-time `/v1/rag/ingest` and guard it against duplicate ingestion. Fix the prompt template typos.
