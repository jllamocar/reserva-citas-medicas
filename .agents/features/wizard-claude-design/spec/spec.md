# Wizard Claude Design

| | |
| --- | --- |
| **Status** | Implemented. Keyboard, open-panel AXE and medic fallback verified. Step 2 consultorios verified with the `POST` intercepted; no save with a 3-digit value was exercised by this verification |
| **Date** | 2026-11-04 |
| **Scope** | `mediapp-frontend` only |
| **Affects** | New `ConsultDesignComponent`, `ConsultDesignForm`, `ConsultDesignStore`, `model/consult-room.ts`; `app.routes.ts`, `layout.component.html`, `index.html`, `styles.css` |
| **Design** | [Wizard alta de atención médica](https://claude.ai/code/artifact/5a25237f-99d9-43e3-98cb-108e8674a4c2) (private to the owner's account) |
| **Local copy** | `../resources/Main.dc.html`, version `1793839597-b743` |

---

# Part 1 — Specification

## Problem

The working consult wizard (`pages/consult-wizard`, root feature `wizard`) is a plain Material stepper
with English labels and no visual hierarchy. A designed version now exists: a three-step, card-based
flow with a Spanish UI, a green accent, a clear summary and a success screen.

The design is an interactive mock-up with invented data. Parts of it do not match the real API, so
it cannot be transcribed as it stands (see Design vs. Real Data).

## Goal

A new wizard screen that matches how the design looks, built with this project's Angular Material
components and conventions, and saving through the existing `POST /v1/consults` contract.

## Scope

In scope:

* New lazy route `pages/consult-wizard-design` and a new sidenav entry.
* New component, form and store.
* Step 1 — medic, patient, date, diagnosis, treatment and exam checkboxes.
* Step 2 — consultorio picked from the design's selectable cards.
* Step 3 — summary, confirmation and success screen.
* The design's copy in Spanish, its colors, fonts, spacing and states.

Out of scope:

* **Any change to `ConsultWizardComponent`, `ConsultWizardForm` or `ConsultWizardStore`.** The current
  wizard stays available at its own route, including its `ngClass` medic card.
* Backend or database changes, including a consultorio/room entity.
* Editing, listing or searching consults.
* Authentication: `idUser` stays a named constant set to `1`.
* The design's mock medics, patients and exams. Nothing from them is hardcoded. The six consultorios are
  the one exception: they are a frontend catalog taken from the design (see Decisions).
* Dark theme. The application is light-only (`color-scheme: light`).

## Design vs. Real Data

The design wins on appearance. The API wins on data.

| Design | Real project | Decision |
| --- | --- | --- |
| Step 2 picks a consultorio (`C-101`) with floor, specialty and equipment | No such entity. `Consult.numConsult` is `varchar(3)`, so `C-101` would fail on insert | Use the design's six consultorios as a frontend catalog. Each one has a separate 3-digit `numConsult` (`101`): the payload sends the digits and the screen always shows the label. Floor, specialty and equipment are display-only and are not persisted |
| Patient shows `HC 00421` | `Patient` has no clinical history number | Show `DNI {{dni}}` in the select and in the summary |
| Medic shows a specialty name | `Medic` only has `idSpecialty` | Resolve the name through `SpecialtyService`. If it is missing, show `CMP {{cmpMedic}}` |
| Medic names carry `Dr.` / `Dra.` | No title or gender field | Show `primaryName surname`, with no title |
| One diagnosis and one treatment | The current wizard supports N details | Follow the design: one pair, sent as `details: [{ diagnosis, treatment }]`. The API accepts one or more |
| Free-length textareas | `diagnosis` max 70, `treatment` max 150 | Enforce the limits and show a character counter |
| Fixed list of 9 exams | `GET /v1/exams` | One checkbox card per real exam, sorted as returned |
| Saving succeeds instantly | Real HTTP call can fail | Add saving and error states (see UI Flow) |

## Visual Translation

| Design element | Implementation |
| --- | --- |
| Page header with `+` tile, "Registro de atenciones", "Nueva atención médica" | Plain markup with `mat-icon` (`add`), below the existing `MEDIAPP` toolbar |
| Step buttons with number or check | `mat-stepper` `linear`, `matStepLabel` for "Paso N" + title, `matStepperIcon` for the check |
| White content card | `mat-card appearance="outlined"` or a plain `section`, radius `14px` |
| `select`, `input type="date"`, `textarea` | `mat-form-field appearance="outline"` with `mat-select`, `matDatepicker`, `textarea matInput` |
| Exam cards | `mat-checkbox` inside a card with a selected class |
| Consultorio cards | Native `button` with `aria-pressed`, with the design's label, floor, check circle, specialty and equipment chips |
| Back / Next / Confirm | `mat-stroked-button` and `mat-flat-button`, `44px` high |
| Footer | Bar with `border-top`, background `#FAFBFA`, Back on the left, hint and Next on the right |
| Exam chips in the summary | Plain `span` pills. No chip component is needed because they are read-only |

Design tokens:

| Token | Value |
| --- | --- |
| Accent | `#0E6B5A` |
| Page background | `#EEF2F0` |
| Surface | `#FFFFFF` |
| Text / secondary text | `#14211D` / `#4B5B56` |
| Border | `#D5DDDA` |
| Selected background | `#E3F1EC` (exams), `#F0F8F5` (consultorio cards) |
| Equipment chip | `#EEF2F0`, `#D6EBE3` when the card is selected |
| Success / pending hint | `#1E6B4A` / `#8A3B12` |
| Fonts | `Public Sans` (400–700), `IBM Plex Mono` (500–600) for the consultorio label |
| Layout | Max width `1040px`, content padding `32px`, section gap `24px`, control height `44px` |

## UI Flow

**Step 1 — Datos de la atención.** Heading plus "Los campos marcados con * son obligatorios." Medic,
patient and date in a responsive grid (`auto-fit`, `minmax(260px, 1fr)`), then diagnosis, treatment
and the exam group, titled "Exámenes solicitados · N seleccionados". The date uses `[min]` = today.
Exams are optional.

**Step 2 — Consultorio.** Heading "Selecciona el consultorio", as in the design. Six cards (`auto-fill`,
`minmax(280px, 1fr)`, gap `16px`, min-height `180px`), each with the label in `IBM Plex Mono`, `Piso N`, a
`28px` check circle, the specialty and the equipment chips. Selecting a card replaces the previous one.
The unselected border stays `#6F7E79`, not the design's `#B9C5C1`, to keep 3:1.

**Step 3 — Resumen.** Four cards (medic, patient, date, consultorio with `Piso N · Especialidad`; the
last one tinted), then a block with diagnosis, treatment and exam pills, or "Sin exámenes solicitados".
The date is long-form in Spanish, for example "miércoles, 4 de noviembre de 2026".

**Footer hint.** Step 1 lists what is missing ("Falta: médico, fecha") or says "Datos completos".
Step 2 says "Selecciona un consultorio" or "Consultorio C-101 seleccionado". *Siguiente* stays
disabled while the step is incomplete; it does not open a snackbar as the current wizard does.

**Saving.** *Confirmar atención* is disabled during the request, so a second `POST` cannot start. On
failure the wizard stays on step 3 and shows `error.error?.message` in the existing `MatSnackBar`
style. If the catalogs fail to load, an alert is shown, as in the current wizard.

**Success.** The summary is replaced by the design's success panel, with patient, medic, date and
consultorio label. Focus moves to its heading. Steps can no longer be edited. *Registrar otra atención*
clears the form and returns to an empty step 1.

## Decisions

**A new component, not a restyle.**
The current wizard keeps working, and it can be compared side by side with the new one. Its spec also
required not editing the component in place.

**New form, shared rules.**
`ConsultDesignForm` holds a single diagnosis/treatment pair, exam toggling and the selected consultorio,
so its shape differs from `ConsultWizardForm`. It imports `MAX_DIAGNOSIS` and `MAX_TREATMENT` from
`consult-wizard.form.ts` instead of redefining them, and repeats the date format and the blank check.
The payload keeps the same `ConsultListExamDTO` shape, with the date as `yyyy-MM-dd'T'HH:mm:ss` and no
timezone offset.

**Consultorios are a frontend catalog (user decision, replaces "keep `C1`–`C99`").**
`CONSULT_ROOMS` in `model/consult-room.ts` holds the design's six consultorios. There is no backend
entity: only the 3-digit `numConsult` is stored, so the label, floor, specialty and equipment of a saved
consult cannot be read back, and the catalog is not linked to the medic's specialty. `$room` replaces
`$numConsult` in the form and is `null` when empty. The current wizard keeps `C1`–`C99`.

**The store adds only specialties.**
`ConsultDesignStore extends ConsultWizardStore` and adds one `httpResource` over
`SpecialtyService.resourceUrl`, so the current wizard does not gain an extra request. A failed
specialty request must not block the wizard, because the medic falls back to the CMP.

**Scoped theme.**
The accent is set on the component `:host` by overriding `--mat-sys-primary`, `--mat-sys-on-primary`,
`--mat-sys-primary-container` and related variables. The global azure theme and every other screen stay
as they are. `mat-select` panels and the datepicker render in the CDK overlay, outside `:host`, so
they need a `panelClass` and a matching global rule in `styles.css`, or they will keep the azure color.

**Fonts.**
Add `Public Sans` and `IBM Plex Mono` to the existing Google Fonts links in `index.html`, and apply them
only on the wizard's `:host`.

**Spanish dates without a global locale.**
The summary date uses `Intl.DateTimeFormat('es-PE', ...)` in a `computed()`, so no locale has to be
registered. The datepicker gets `{ provide: MAT_DATE_LOCALE, useValue: 'es-PE' }` in the component's
`providers`.

**Accessibility overrides the design in two places.**
Unvisited steps must not use the design's `opacity: 0.75`: `#4B5B56` at that opacity on `#EEF2F0`
gives 3.59:1, below the 4.5:1 AA minimum for 12px text. Keep full opacity and rely on the border. The
design's `#B9C5C1` control border gives 1.78:1, so controls keep Material's outline color; selectable
cards use a border with at least 3:1.

**Selected states use `[class.x]` bindings.**
This is the frontend `CLAUDE.md` rule. The new screen has no medic cards, and the `ngClass` in the
current wizard is untouched.

**The linear stepper allows forward header clicks.**
The design lets users jump only backwards. `mat-stepper` also allows clicking a later step once the
earlier ones are complete. This is accepted because `[completed]` still gates every step.

## Expected Files

New:

* `model/consult-room.ts` (added by the user's step 2 change, see Part 2)
* `store/consult-design.store.ts`
* `pages/forms/consult-design.form.ts`
* `pages/consult-design/consult-design.component.{ts,html,css}`
* `pages/consult-design/day-first-date.adapter.ts` (added during implementation, see Part 2)
* `pages/consult-design/spanish-datepicker-intl.ts` (added during the audit, see Part 2)

Changed:

* `app.routes.ts` — lazy `pages/consult-wizard-design` route
* `pages/layout/layout.component.html` — sidenav entry
* `index.html` — fonts
* `styles.css` — overlay panel rule only

Reused without changes: `ConsultService.saveTransactional`, `MedicService`, `PatientService`,
`ExamService`, `SpecialtyService` and the models.

No new dependencies. The initial bundle already exceeds its 500 kB budget warning, so the screen must
stay lazy-loaded and must not add to the initial chunk.

## Acceptance Criteria

Evidence tags: **[HTTP]** a real save from the screen, read back with `GET /v1/consults`; **[browser]**
real Chrome against the running backend; **[keyboard]** same, driven only by real key events;
**[mocked POST]** same, with `POST /v1/consults` intercepted in the browser; **[mocked GET]** same, with a
catalog response replaced in the browser; **[build]** compiled only.

* [x] The sidenav entry opens `/pages/consult-wizard-design`. — **[keyboard]** Tab to the entry, Enter.
* [x] `/pages/consult-wizard` still works, and its files are unchanged. — **[browser]**, and file
      timestamps predate this feature.
* [x] Medics, patients, exams and specialties come from the running backend, and no mock data for them
      exists in the code. The consultorios are a frontend catalog taken from the design; only the
      3-digit number is stored, and no backend entity exists. — **[browser]**, plus a search of `src/app`
      for the design's mock medic, patient and exam values.
* [x] A medic with an unknown specialty, or a failed specialty request, shows the CMP. — **[mocked GET]**
      for a `500` on `/v1/specialties`, an `idSpecialty` missing from the list and a `null` one, with no
      alert and the flow reaching the summary. The database still has no real medic in that state.
* [x] *Siguiente* is disabled in step 1 until medic, patient, a valid date, diagnosis and treatment
      are present, and the hint names what is missing. — **[browser]**
* [x] A past date, a blank diagnosis or treatment, and text over 70 / 150 characters are rejected. —
      **[browser]** and **[keyboard]**; `maxlength` cuts 71 and 151 characters to 70 and 150.
* [x] Exams can be toggled, the counter updates, and none is required. — **[keyboard]** marking and
      unmarking with Space; **[mocked POST]** reaching the summary with none.
* [x] The design's six consultorio cards render, and selecting one deselects the previous one. —
      **[keyboard]** and **[browser]**, including `aria-pressed` and the computed card styles.
* [x] *Siguiente* is disabled in step 2 until a consultorio is selected. — **[browser]**
* [x] The summary shows every entered value, including the Spanish long date, the consultorio label with
      `Piso N · Especialidad`, and the empty-exams text. — **[browser]**
* [ ] A successful save returns `201` and shows the success panel with the saved data. — The panel with
      the consultorio label is **[mocked POST]** only. **This verification sent no real save with a
      `101`-style value.** The earlier `C1`–`C99` version passed **[HTTP]**: one click sent one `POST`,
      which returned `201` with `Location: .../v1/consults/7`, and `GET` returned `C98`,
      `2026-12-05T00:00:00`, user 1, patient 1, medic 6 and the one detail, unchanged.
* [ ] The payload matches the `ConsultListExamDTO` contract in the root `wizard` spec. — The captured body
      has `numConsult: "202"` and no catalog fields, **[mocked POST]** only. The backend accepted the
      earlier version's body with two exams (**[HTTP]**, `C98`).
* [x] A failed save stays on step 3, shows the backend message and allows a retry. — **[mocked POST]**
* [x] A double click on *Confirmar atención* sends one request. — **[mocked POST]**
* [x] *Registrar otra atención* returns to an empty step 1, and a second consult can be registered. —
      **[mocked POST]**
* [x] Accent and fonts apply to this screen, including the select and datepicker panels, and no other
      screen changes. — **[browser]**; compared with `/pages/exam` and the current wizard.
* [x] The screen has no horizontal scroll at 375px wide. — **[browser]** on steps 1, 2 and 3; steps 2 and 3
      also at 320px.
* [x] It passes AXE checks, works with the keyboard, and focus moves to the success heading. —
      **[keyboard]** for the whole flow and focus. axe-core 4.10 (WCAG A/AA, 2.1 AA, 2.2 AA, best practices)
      found no violations in the component on every state, or in the open medic, patient, month and year
      panels. Limits: a whole-document scan reports `button-name` on the two icon buttons of the shared
      layout toolbar, outside this screen and left as they are. axe could not decide on `color-contrast` for
      some nodes, so the screen's main text and background pairs were computed by hand (lowest 5.18:1). No screen reader was
      used.
* [x] `npx ng build` succeeds with no new errors. — **[build]**, with the warnings listed in Part 2.

## Prerequisite

Same as the root `wizard` feature: a reachable backend and database, a `user_data` row with
`id_user = 1`, and at least one medic, patient and exam. To open the online design, the implementer
needs access to the owner's account; otherwise use `../resources/Main.dc.html`.

---

# Part 2 — Implementation

*Verified on 2026-11-04 in headless Chrome against the running backend, with every write intercepted.
The general run, adapted to the consultorio cards, passed 43 of 43 checks; the step 2 run passed 35 of 35,
and the fallback and typed-date run 20 of 20. The keyboard run passed 19 of 22: the 3 failures are the
toolbar `button-name` result from whole-document scans, described in the AXE criterion.*

## Deviations from Part 1

* **Step 2 consultorios (requested by the user).** The user tried the screen and found step 2 looked like
  the current wizard, so the `C1`–`C99` grid was replaced by the design's cards, overriding the original
  decision. The grid uses `minmax(min(280px, 100%), 1fr)` rather than a plain `280px`, so a card cannot
  overflow below about 350px wide. Selected cards use `17px` padding so the `2px` border does not shift them.
* **Date input parsing.** `DayFirstDateAdapter` was added. `NativeDateAdapter` uses `Date.parse`, so
  with `es-PE` a typed `4/11/2026` would have been read as April 11. It also covers `-` and `.` separators
  and 2-digit years, which the audit found were still swapped (`5/12/27` became May 12).
* **Past dates.** Besides the datepicker's `[min]`, `ConsultDesignForm` validates the date in its
  schema, so the footer hint and gating do not depend on the input.
* **Theme location.** The accent lives in a `.consult-design-theme` class in `styles.css`, applied to
  the host and to the panels through `panelClass`, so colors are defined once. The spec proposed
  `:host`, which would have needed a copy for the overlays.
* **Datepicker background.** `panelClass` reaches `mat-calendar`, not the container that paints the
  background, so `styles.css` also has a `.mat-datepicker-content:has(...)` rule.
* **Stepper styling.** The bordered step cards need `:host ::ng-deep`, because Material has no tokens
  for them. It is scoped to this component and is the first use of `::ng-deep` in the project.
* **Step icons.** Material reports a completed editable step as `edit` and always shows a number on
  the active step. `edit` therefore renders the check, and the `number` icon renders one on the final
  step once the consult is confirmed.
* **Medic fallback.** The earlier note that every stored value starts with `CMP` was wrong: medics 3 and 8
  have `147852` and `0000000001`. The label now adds the prefix only when it is missing, so it reads
  `CMP000103` or `CMP 147852`.
* **Summary grid.** `minmax(200px, 1fr)` instead of the design's `220px`. At `220px` the fourth card was
  2px short and wrapped alone onto a new row.
* **Control height.** Form fields keep Material's `56px` outline height, not the design's `44px`, so the
  floating label still works. Buttons are `44px`.
* **Saving state.** *Confirmar atención* uses `disabledInteractive`, because a natively disabled button
  dropped keyboard focus to `body` during the request. Steps 1 and 2 are also not editable while saving:
  going back during a request left the user on step 1 with no success panel.
* **Keyboard focus.** A `3px` accent outline on buttons, step headers and exam cards, because Material's
  focus state was nearly invisible on step headers and flat buttons. This is a second, narrow
  `::ng-deep` use, and it replaces the rule that only covered the number cards.
* **Spanish datepicker text.** `SpanishDatepickerIntl` is provided on the component. `MAT_DATE_LOCALE` does
  not translate the toggle or calendar labels, and the visible *Close calendar* button was in English.
* **Overlay theme.** `styles.css` also targets `.mat-datepicker-content:has(...)`, because that close button
  sat outside `mat-calendar` and kept the azure colors. The select panel is set to white.
* **Language and stepper role.** The host has `lang="es"`, because `index.html` declares `en`, and the
  stepper has `role="group"`, because `aria-label` is not allowed on an element with no role.
* **Disabled button.** It uses the design's `#D5DDDA` and `#4B5B56`.

## Build and Tests

* `npx ng build` passes. The screen is a lazy chunk of 56.90 kB. The initial total is 961.25 kB, and the
  500 kB initial budget warning is the known one.
* **Warning from this feature:** `consult-design.component.css` is 7.44 kB, over the 4 kB warning budget and
  0.56 kB under the 8 kB error budget, so there is little room left.
* Backend: `mvnw -DskipTests compile` passes with nothing to recompile. That is a compile, not a full
  package, and no backend source changed.
* `ng test`: 27 passed, 2 failed. Both failures are in `app.spec.ts`, with a missing router provider
  behind `RouterLink`. That spec declares no router, and the layout already used `routerLink` before
  this feature. It was not re-run without this feature's changes.
* No unit spec was added for this feature. The Chrome runs were throwaway scripts outside the project.

## Pending

* A verified real save with a `101`-style value. It needs one deliberate save from the screen, read back
  with `GET /v1/consults`. Consult 8 (`102`, texts `sdsasdas` / `dasdasd`, medic 5, patient 2) was found in
  the database at the end of this verification. No script here sent it: every `POST` was intercepted and none of
  them uses those values. It suggests the backend accepts the value, but its request and the screen's
  result were not observed, so it is not counted as evidence.
* The `consult_exam` rows of consult 7. `GET /v1/consults` does not expose them, so the two exams sent
  are confirmed as accepted, not as stored.
* Test consult 7 (`C98`, saved by the earlier version, texts starting with `PRUEBA`) remains in the shared
  database until someone removes it.
* A pass with a real screen reader. The calendar and snackbar render outside the host, so they do not
  inherit its `lang="es"`.
* The two unnamed icon buttons in the shared layout toolbar, which fail `button-name` in the whole-document scans.
