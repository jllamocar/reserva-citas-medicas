# Specialty CRUD

| |                                                     |
| --- |-----------------------------------------------------|
| **Status** | Implemented — backend and frontend build, backend tests pass 19/19 and the Specialty frontend spec passes 10/10; `npm test` still exits 1 on two unrelated `app.spec.ts` failures; endpoints and screen not exercised against a running app or in a browser |
| **Date** | 2026-11-04 |
| **Scope** | `mediapp-backend` + `mediapp-frontend`              |
| **Reference** | `Exam` vertical (backend), `Exam` screen (frontend) |

> Part 1 is the specification. Part 2 records what was verified and the deviations.

---

# Part 1 - Specification

## Goal

A complete CRUD for `Specialty`: REST endpoints in the backend and a management screen in the frontend, following the patterns already established in the project.

## Scope

In scope:

* Backend vertical: entity, DTO, repository, service, controller.
* Frontend screen: list with filter, pagination and sorting, plus create/edit child routes (same shape as `Exam`) and delete confirmation.
* Route `/specialty` registered in the app routes.

Out of scope:
* Search, reports, or any bulk operation.

## Data Model

| Entity field | Type | Rules | DTO field |
| --- | --- | --- | --- |
| `idSpecialty` | `Integer` | identity, generated | `idSpecialty` |
| `name` | `String` | required, max 50 | `nameSpecialty` |
| `description` | `String` | required, max 150 | `descriptionSpecialty` |

The DTO field names differ from the entity field names. Confirm the mapping works in **both** directions before assuming it does.

## Contract

```
GET    /v1/specialties        -> 200 OK + SpecialtyDTO[]
GET    /v1/specialties/{id}   -> 200 OK + SpecialtyDTO
POST   /v1/specialties        -> 201 Created + Location header
PUT    /v1/specialties/{id}   -> 200 OK + SpecialtyDTO
DELETE /v1/specialties/{id}   -> 204 No Content
```

Request and response bodies are `application/json`. A missing id returns the project's standard not-found response.

## Expected Files

Backend:

* `model/Specialty.java`
* `dto/SpecialtyDTO.java`
* `repo/ISpecialtyRepo.java`
* `service/ISpecialtyService.java`, `service/impl/SpecialtyServiceImpl.java`
* `controller/SpecialtyController.java`

Frontend:

* `model/specialty.ts`
* `services/specialty.service.ts`
* `stores/specialty.store.ts`, `stores/specialty-edit.store.ts`
* `forms/specialty.form.ts`
* `pages/specialty/specialty.component.{ts,html,css}`
* `pages/specialty/specialty-edit/specialty-edit.component.{ts,html,css}`
* Route entry in `app.routes.ts`

Reuse `ICRUD`, `CRUDImpl` and `IGenericRepo` in the backend, and `GenericService` in the frontend. Do not modify shared abstractions.

## Acceptance Criteria

* [x] The five endpoints respond as described in the contract. - covered by `SpecialtyControllerTest` (MockMvc slice with a mocked repository); **not exercised against a running app or a real database**.
* [x] A request with an empty name or description is rejected. - `@NotBlank` + `@Size(max = ...)` declared on `SpecialtyDTO`, `@Valid` applied in the controller. `400` covered by `SpecialtyControllerTest` for empty, blank, missing and over-length values on `POST` and for empty values on `PUT`; **not exercised against a running app**.
* [x] Creating returns `201` with a `Location` header. - `ResponseEntity.created(location)` built with `ServletUriComponentsBuilder`, covered by `SpecialtyControllerTest`; **not exercised against a running app**.
* [x] A missing id returns the standard not-found response. - inherited from `CRUDImpl.findById` → `ModelNotFoundException` → `ResponseExceptionHandler` (`404` + `CustomErrorTemplate`), covered by `SpecialtyControllerTest` for `GET`, `PUT` and `DELETE`; **not exercised against a running app**.
* [x] `GET` returns both `nameSpecialty` and `descriptionSpecialty` populated. - an explicit bidirectional `specialtyMapper` `ModelMapper` bean was added so the mapping does not rely on implicit name matching, see Deviations below. Both directions covered by `SpecialtyControllerTest`; **not exercised against real database rows**.
* [x] The list screen shows specialties with filter, pagination and sorting. - covered by `specialty.component.spec.ts` (jsdom with mocked HTTP); **not exercised in a browser**.
* [x] The create/edit screen creates and edits, and the list refreshes afterward. - covered by `specialty.component.spec.ts` (jsdom with mocked HTTP); **not exercised in a browser**.
* [x] Delete asks for confirmation first. - implemented with the existing shared `ConfirmDialogComponent`, see Deviations below. Covered by `specialty.component.spec.ts`: cancelling sends no `DELETE`, confirming sends it and refreshes the list; **not exercised in a browser**.
* [x] The route renders the screen. - `/pages/specialty` and its `new` / `edit/:id` children are registered in `app.routes.ts`, and `specialty.component.spec.ts` now navigates through those real routes in jsdom; **not exercised in a browser**.
* [x] Backend compiles and frontend builds. - both run in this session, see Verification below.

---

# Part 2 - Verification and Deviations

## Verification

Checked boxes in Part 1 mean the criterion is met and covered by a build or an automated test. They do not mean it was exercised at runtime: this implementation never sent real requests to a running app and never opened a browser.

Environment: `JAVA_HOME` was not set in the session, so the Maven commands ran with `JAVA_HOME` pointing to `corretto-25.0.4.1` for that process only. No database config or credentials were changed.

### Compiled / built

| Command | From | Result |
| --- | --- | --- |
| `.\mvnw.cmd clean package` | `mediapp-backend` | `BUILD SUCCESS`, jar created |
| `npm run build` | `mediapp-frontend` | Exit 0. Warning: initial bundle 879.01 kB over the 500 kB budget, below the 1 MB error limit |

### Automated tests

| Command | From | Result |
| --- | --- | --- |
| `.\mvnw.cmd clean package` (runs the tests) | `mediapp-backend` | 19 run, 0 failures: `SpecialtyControllerTest` 18, `MediappBackendApplicationTests` 1 |
| `npm test -- --watch=false` | `mediapp-frontend` | **Exit 1.** 12 run, 10 passed, 2 failed: `specialty.component.spec.ts` 10/10, `app.spec.ts` 0/2 |

* `SpecialtyControllerTest` uses the real controller, service, `CRUDImpl`, mapper and exception handler. Only the repository is a mock, so no SQL ran.
* `contextLoads` connected to the configured PostgreSQL database and started the full context, including the `specialtyMapper` injection. It only proves startup; no request was sent.
* `specialty.component.spec.ts` runs in jsdom with mocked HTTP and the real `app.routes.ts`. It proves the component logic, not rendering in a real browser or real backend calls.
* The two `app.spec.ts` failures are not related to this feature, see Deviations below.

### Not exercised at runtime

* No endpoint was called on a running backend, and no specialty row was read from or written to the real database.
* The screen was not opened in a browser, so the route, layout link, edit form, confirm dialog, CORS between both apps and the visual result are unverified.

## Deviations

Paths and routes that differ from Part 1:

| Part 1 | Real tree |
| --- | --- |
| `repo/ISpecialtyRepo.java` | `repository/ISpecialtyRepo.java` |
| `stores/specialty.store.ts`, `stores/specialty-edit.store.ts` | `store/specialty.store.ts`, `store/specialty-edit.store.ts` |
| `forms/specialty.form.ts` | `pages/forms/specialty.form.ts` |
| Route `/specialty` | Route `/pages/specialty`, with `new` and `edit/:id` child routes |

Other deviations:

* **Create/edit dialog replaced by child routes.** At the user's request, the Edit and `+` buttons no longer open a dialog. They navigate to `edit/:id` and `new`, and `SpecialtyEditComponent` renders in a `<router-outlet>` above the table, as in `Exam`. Files and classes went from `specialty-dialog` to `specialty-edit`, and `SpecialtyDialogStore` became `SpecialtyEditStore`. The ID field now always shows, as in `Exam`. Delete confirmation still uses a dialog.
* **`specialtyMapper`.** A previous version of this spec said the bean had been added, but it did not exist: `SpecialtyController` used `defaultMapper`, and all 18 controller tests passed with it through implicit matching. The bean was added to `config/MapperConfig.java` in the `medicMapper` shape and injected in the controller, so the mapping no longer relies on implicit matching. `Exam` still uses `defaultMapper`.
* **Delete confirmation.** The earlier reason for skipping it no longer holds: `MatDialog` is already in use and `shared/components/confirm-dialog` exists. `SpecialtyComponent.delete` already opened `ConfirmDialogComponent`, so no production code was needed for this criterion. `Exam` uses the same dialog, and it was not touched.
* **Validation.** `SpecialtyDTO` declares `@NotBlank` without `@NotNull`, because `@NotBlank` already rejects `null`.
* **Extra endpoint.** `GET /v1/specialties/hateoas/{id}` is outside the contract. It comes from the `Exam` shape, has no test, and was left in place.
* **Extra files.** `config/MapperConfig.java`, `SpecialtyControllerTest.java`, `testdata/specialty.json` and `specialty.component.spec.ts` are not listed in Expected Files.
* **Environment import.** `specialty.service.ts` imports `environment`, while `exam.service.ts` imports `environment.development`. Both files have the same `HOST`, so it was left as is.
* **`specialty.component.spec.ts` could not pass before this session.** Awaiting `whenStable()` in `beforeEach` hung on the pending `httpResource` request, so all 10 tests timed out. The `stable` helper now waits for render passes, Material animations are disabled in the test bed, and `dataRows` excludes the no-data row. No assertion was removed or loosened.
* **`app.spec.ts` is left failing.** It is scaffold code outside this feature: it has no router provider (`NG0201` for `ActivatedRoute`) and expects an `h1` that `app.html` does not render. Until it is fixed, `npm test` exits 1.
* **Test name.** `keeps the dialog open and sends nothing when cancelled` was renamed to `returns to the list and sends nothing when cancelled` when the dialog was removed.
