# Consult Wizard

| | |
| --- | --- |
| **Status** | Implemented |
| **Date** | 2026-11-02 |
| **Scope** | `mediapp-backend` + `mediapp-frontend` |
| **Affects** | `ConsultController`, `ConsultServiceImpl`, `ConsultDTO`, `ConsultDetailDTO`, `ConsultListExamDTO`, `IConsultExamRepo`, `ConsultWizardComponent`, `ConsultWizardForm`, `ConsultWizardStore`, `ConsultService` |

> Specification only; Part 2 is written after implementation.

---

# Part 1 — Specification

## Problem

Registering a consult is not a one-form operation. It needs a patient, a medic, a date, a consult
number, N diagnosis/treatment lines and N exams — three different cardinalities and two different
selection styles (dropdown, card picker, number grid). A single `MatDialog` like the one `Specialty`,
`Patient` or `Medic` use cannot carry that without becoming a wall of controls.

The sidenav already offers the entry point: `pages/layout/layout.component.html` has a
**Register Consult W.** button pointing at `/pages/consult-wizard`.

## Goal

A three-step wizard screen that collects the whole consult in one flow and persists header, details
and exams in **one request and one transaction**. Nothing is written until the user confirms on the
last step.

## UI Rules
Use Figma MCP the project #159xxjka to implement the UI
The UI looks like /resources/image1.png

## Scope

In scope:

* Create a new angular route and new component for consult-wizard, with forms and store.
* Not edit consult-wizard.component, its mandatory
* New Screen `pages/consult-wizard` reached from the existing sidenav entry.
* Step 1 — patient, date, diagnosis/treatment lines, exams, medic.
* Step 2 — consult number picked from a grid.
* Step 3 — review and save.
* One transactional `POST /v1/consults` that writes `consult`, `consult_detail` and `consult_exam`.
* Client-side gating so an incomplete consult can never reach the backend.

Out of scope:

* Editing or deleting a consult from the wizard. It is **create-only**.
* Listing consults, searching them, or any report over them.
* Authentication. `idUser` is fixed (see Decisions).
* Fixing the nested-`MedicDTO` read mapping on `GET /v1/consults` (see Known starting state).
* Creating patients, medics or exams from inside the wizard.

## Data Model

Existing tables, none of them is created by this feature:

| Entity | Key columns | Notes |
| --- | --- | --- |
| `Consult` | `idConsult`, `patient`, `medic`, `user`, `numConsult`, `consultDate`, `details` | `numConsult` is **`length = 3`**; `user` is `nullable = false` |
| `ConsultDetail` | `idDetail`, `consult`, `diagnosis` (70), `treatment` (150) | `@ManyToOne` back to `Consult`, cascaded from it |
| `ConsultExam` | `consult` + `exam` | `@IdClass(ConsultExamPK)`, composite PK, no surrogate id |

The DTO side is asymmetric with the entity side on two points, and both matter:

* `ConsultDTO.idUser` is an `Integer`, `Consult.user` is a `User` entity. The mapping relies on
  ModelMapper's implicit `idUser` <-> `user.idUser` matching — the same mechanism that already
  resolves `MedicDTO.idSpecialty` <-> `Medic.specialty.idSpecialty`. **Verify it in both directions
  before assuming it works**; if it does not, add a `consultMapper` bean to `MapperConfig` rather
  than changing the DTO.
* `ConsultDetailDTO.consult` carries `@JsonBackReference`, so a detail must **not** include its
  parent consult in the request body. The parent link is set server-side.

## UI Flow

**Step 1 — Principal.** Patient `mat-select`, date `mat-datepicker` (`[min]` = today), a
diagnosis + treatment pair with an *Add Detail* button that pushes into a list of
`mat-expansion-panel`s, an exam `mat-autocomplete` with an *Add Exam* button and a removable
`mat-list`, and a grid of medic `mat-card`s where clicking one selects it (visual state through
`ngClass`). Each card shows the medic's name, CMP and photo, or a `person` icon when there is no
photo.

**Step 2 — N° Consult.** A `mat-grid-list` of numbers. The selected tile is highlighted. *Next* is a
manual handler, not `matStepperNext`: with no number chosen it shows a `MatSnackBar` message and
stays.

**Step 3 — Review.** Read-only summary of patient, medic, consult number and date, plus *Save*.

After a successful save the screen resets itself: form, stepper, details, exams, medic and consult
number all go back to empty.

## Decisions

**One request, one transaction, one endpoint.**
`POST /v1/consults` receives `ConsultListExamDTO` and `ConsultServiceImpl.saveTransactional` writes
header, details and exam links under a single `@Transactional`. No "create consult then attach
exams" two-step, which would leave orphan headers when the second call fails.

**The wizard sends whole `Patient`, `Medic` and `Exam` objects, not ids.**
They come straight from `GET /v1/patients`, `/v1/medics` and `/v1/exams`, so they already satisfy the
`@NotNull` fields of the nested DTOs. Only the id drives the foreign key on write; the rest of the
payload is ignored by Hibernate because none of those associations cascades.

**The consult number is picked from a grid and rendered as `C{n}`.**
`Consult.numConsult` is `@Column(length = 3)`, so the grid must stop at **99** — `C100` is four
characters and fails at insert time. Do not widen the column: the schema lives in a shared Supabase
database and `ddl-auto: update` will not reliably alter an existing `varchar(3)`.

**`idUser` is hardcoded to `1`.**
There is no authentication in the project yet. The value must sit behind a single named constant or
TODO in the component, not scattered.

**Nested validation is explicit.**
`@Valid` on the controller argument does **not** cascade into `ConsultListExamDTO.consult` or
`lstExam` on its own. Annotate those fields with `@Valid` so a malformed consult is a `400`, not a
`500` from the database.

**Length constraints live in the DTO, not only in the entity.**
`diagnosis` (70) and `treatment` (150) must carry `@Size` in `ConsultDetailDTO`, and the frontend
must enforce the same limits. Without it, an over-long diagnosis is a constraint violation surfaced
as a `500`.

**The wizard blocks invalid states client-side.**
Save is unreachable unless patient, date, medic, consult number and at least one detail are present.
`consultDate` is dereferenced when building the payload, so a null date must be impossible to reach,
not merely rejected by the server.

**The same exam cannot be added twice.**
`consult_exam` has a composite primary key; a duplicate row is a PK violation and a `500`. The
wizard filters an exam already in the selected list instead of relying on the database to complain.

**The date is sent without a timezone offset.**
`Consult.consultDate` is a `LocalDateTime`. Confirm how the chosen serialization is parsed before
settling on it — a trailing `Z` from `Date.toISOString()` is the risky case; a plain
`YYYY-MM-DDTHH:mm:ss` string is the safe one.

## Contract

```
POST /v1/consults   -> 201 Created + Location header
```

Request body is `application/json` and is a `ConsultListExamDTO`:

```jsonc
{
  "consult": {
    "patient":  { "idPatient": 1, "firstName": "...", "lastName": "...", "dni": "12345678", "phone": "...", "email": "..." },
    "medic":    { "idMedic": 1, "idSpecialty": 1, "primaryName": "...", "surname": "...", "cmpMedic": "..." },
    "idUser":   1,
    "numConsult": "C12",
    "consultDate": "2026-08-20T10:00:00",
    "details": [
      { "diagnosis": "Gripe", "treatment": "Paracetamol" }
    ]
  },
  "lstExam": [
    { "idExam": 3, "nameExam": "...", "descriptionExam": "..." }
  ]
}
```

| Situation | Response |
| --- | --- |
| Valid payload | `201` + `Location: .../v1/consults/{id}` |
| `consult`, `patient`, `medic`, `idUser`, `numConsult`, `consultDate` or `details` missing | `400` |
| `diagnosis` or `treatment` over its length | `400` |
| `lstExam` missing | `400`; an **empty array is valid** |
| Unknown `idPatient` / `idMedic` / `idUser` / `idExam` | `400`-class error, never a silent partial write |

The other four endpoints of `ConsultController` (`GET` all, `GET` by id, `PUT`, `DELETE`) already
exist and are **not** part of this feature. The wizard calls only `POST`.

## Expected Files

Backend:

* `model/Consult.java`, `model/ConsultDetail.java`, `model/ConsultExam.java`, `model/ConsultExamPK.java`
* `dto/ConsultDTO.java`, `dto/ConsultDetailDTO.java`, `dto/ConsultListExamDTO.java`
* `repo/IConsultRepo.java`, `repo/IConsultExamRepo.java`
* `service/IConsultService.java`, `service/impl/ConsultServiceImpl.java`
* `controller/ConsultController.java`

Frontend:

* `model/consult.ts`, `model/consult-detail.ts`, `model/consult-list-exam-dto.ts`
* `services/consult.service.ts`
* `store/consult-wizard.store.ts`
* `forms/consult-wizard.form.ts`
* `pages/consult-wizard/consult-wizard.component.{ts,html,css}`
* Route entry in `app.routes.ts`

Reuse `ICRUD`, `CRUDImpl` and `IGenericRepo` in the backend, and `GenericService` in the frontend.
`ConsultService` extends `GenericService<Consult>` and only **adds** `saveTransactional`; it does not
override the inherited methods. Do not modify shared abstractions.


## Acceptance Criteria

* [] The sidenav entry opens the wizard at `/pages/consult-wizard`. — the sidenav button was
      registered and the route registered (as `loadComponent`, see Part 2), and the AOT build 
      resolves both; **not clicked in a browser**.
* [] Step 1 loads patients, exams and medics from the running backend. — the store declares the 
      three `httpResource` calls over `PatientService` / `MedicService` / `ExamService`
      `resourceUrl`; **no request was ever made** (no dev server, no browser).       
* [] Details can be added and removed, and the list reflects both. — Implemented and AOT
      type-checked (`addDetail()` / `removeDetail()` over a `signal<ConsultDetail[]>`);
      **not exercised in a browser**.
* [] Exams can be added and removed; adding an exam already in the list does nothing. — implemented
      twice over: `$filteredExams()` hides an exam already selected, and `addExam()` returns early
      when its `idExam` is already in the list; **not exercised in a browaser**. 
* [] Selecting a medic card highlights it and deselects the previous one. — implemented with a 
      single-value signal (`ConsultWizardForm.$medic`) plus
      `[ngClass]="{ 'medic-card-selected': ... }"` on the `mat-card`, with `NgClass` imported by the
      component (not `CommonModule`). **[build]** only: the AOT build passes, but the wizard's unit
      spec is missing from the project, so the highlight has no test, and it was **not exercised in
      a browser**. This deliberately departs from the frontend `CLAUDE.md` rule against `ngClass`.
* [] Step 2 refuses to advance without a consult number and says so. — `nextManualStep()` opens a
      `MatSnackBar` and returns without calling `stepper.next()`; **not exercised in a browser**.
* [] The highest selectable consult number produces a `numConsult` of at most 3 characters. —
      static fact of the code: the grid is `Array.from({length: MAX_CONSULT_NUMBER}, ...)` with
      `MAX_CONSULT_NUMBER = 99`, and the label is `` `C${n}` ``, so the longest value is `C99` 
      (3 characteres).
* [] *Save* is unreachable while patient, date, medic, consult number or details are missing. —
      implemented as `[disabled]="!$canSave()"` plus the same guard inside `save()`; **not exercised
      in a browser**.
* [] A valid save returns `201` with a `Location` header. — the controller was read and already 
      build the `Location` with `ServletUriComponentsBuilder`; **no live HTTP call was made** in 
      this session.
* [] The saved consult writes one `consult` row, one `consult_detail` row per detail, and one
      `consult_exam` row per exam. — **not verified**; no database was touched, The `ConsultExam` 
       mapping was reparied this session (see Part 2) but that repair is **compile-verified only**.
* [] A consult saved with an empty exam list succeeds and writes no `consult_exam` row. — **[HTTP]**
      `lstExam: []` gave `201`; `consult_exam` kept only the 2 rows of the first consult.
* [] A failure anywhere in the save leaves **no** partial rows in any of the three tables. — **[HTTP]**
      + SQL: an unknown `idExam` (listed after a valid one) and a duplicated exam both failed *after* the
      `consult`, `consult_detail` and first `consult_exam` inserts; afterwards the tables held only the
      rows of the two successful consults (2 / 4 / 2).
* [] A payload with a missing required field is rejected with `400`, not `500`. — **[HTTP]** missing
      `consult`, `idUser`, `lstExam`, and `patient` / `medic` / `numConsult` / `consultDate` / empty
      `details` each gave `400` with the field path in the message.
* [] An over-long `diagnosis` or `treatment` is rejected with `400`, not `500`. — **[HTTP]** 71 / 151
      characters gave `400`; exactly 70 / 150 were saved with `201`.
* [x] `consultDate` round-trips to the database with the date the user picked. — **[HTTP]**
      `2026-08-20T10:00:00` was stored as `2026-08-20 10:00:00` and read back unchanged by
      `GET /v1/consults`. The client formatter (`formatDate(..., "yyyy-MM-dd'T'HH:mm:ss")`) was run in
      Node: a picked 20 Aug 2026 becomes `2026-08-20T00:00:00`, whereas `toISOString()` gives
      `2026-08-20T05:00:00.000Z` in UTC-5. The Angular datepicker itself was not exercised.
* [ ] After a successful save the wizard resets to an empty first step. — **[build]** only
      (`cleanControls()` in the `subscribe` callback, then `stepper.reset()`).

## Prerequisite

* A reachable database with `consult`, `consult_detail` and `consult_exam` already created —
  `ddl-auto: update` will create them from the entities, but the composite-key table must be
  verified rather than assumed.
* A row in `user_data` with `id_user = 1`. `Consult.user` is `nullable = false` and the wizard sends
  a fixed `idUser`; without that row every save fails on the foreign key.
* At least one patient, one medic and one exam, otherwise step 1 has nothing to select.