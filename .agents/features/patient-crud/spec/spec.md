# Patient CRUD

| |                                                     |
| --- |-----------------------------------------------------|
| **Status** | Implemented — backend and frontend build, backend tests pass 79/79 and the Patient frontend spec passes 33/33; `npm test` still exits 1 on two unrelated `app.spec.ts` failures. Endpoints exercised on the running app against in-memory H2, not PostgreSQL. Screen rendered in headless Chrome with GET requests only; create, edit and delete not exercised in a browser. Two Open Points remain undecided |
| **Date** | 2026-11-04 |
| **Scope** | `mediapp-backend` + `mediapp-frontend`              |
| **Reference** | `Exam` vertical (backend), `Exam` screen (frontend), `specialty-crud` (spec and tests) |

> Part 1 is the specification. Part 2 records what was verified and the deviations.

---

# Part 1 - Specification

## Goal

A complete CRUD for `Patient`: REST endpoints in the backend and a management screen in the frontend, following the patterns already established in the project.

## Current State

* Backend: the whole vertical exists (entity, DTO, repository, service, controller). Audit it against this spec and fix real gaps only; do not regenerate it. It has no controller test.
* Frontend: nothing exists except the `/pages/patient` link in `pages/layout/layout.component.html`, which currently leads to no registered route.

## Scope

In scope:

* Backend vertical: audit the existing code and add `PatientControllerTest`.
* Frontend screen: list with filter, pagination and sorting, plus create/edit child routes (same shape as `Exam`) and delete confirmation.
* Route `/pages/patient` with `new` and `edit/:id` children registered in the app routes.

Out of scope:
* Search, reports, or any bulk operation.
* Managing a patient's consults, or cascading a delete to them.

## Data Model

| Entity field | Type | Rules | DTO field |
| --- | --- | --- | --- |
| `idPatient` | `Integer` | identity, generated | `idPatient` |
| `firstName` | `String` | required, 3 to 70 | `firstName` |
| `lastName` | `String` | required, 3 to 70 | `lastName` |
| `dni` | `String` | required, exactly 8 | `dni` |
| `address` | `String` | optional, max 150 | `address` |
| `phone` | `String` | required, exactly 9 | `phone` |
| `email` | `String` | optional, valid email, max 55 | `email` |

The DTO field names are identical to the entity field names, so `PatientController` uses `defaultMapper` and no dedicated `ModelMapper` bean is needed. Confirm the mapping works in **both** directions before assuming it does.

The frontend form applies the same rules as the DTO, so an invalid value is stopped before the request is sent.

## Contract

```
GET    /v1/patients        -> 200 OK + PatientDTO[]
GET    /v1/patients/{id}   -> 200 OK + PatientDTO
POST   /v1/patients        -> 201 Created + Location header
PUT    /v1/patients/{id}   -> 200 OK + PatientDTO
DELETE /v1/patients/{id}   -> 204 No Content
```

Request and response bodies are `application/json`. A missing id returns the project's standard not-found response.

`Consult` has a required foreign key to `Patient` (`fk_consult_patient`). Deleting a patient that has consults must return `409 Conflict` through the existing `DataIntegrityViolationException` handler, and the patient must not be removed.

## Expected Files

Backend (already exist, except the test):

* `model/Patient.java`
* `dto/PatientDTO.java`
* `repository/IPatientRepo.java`
* `service/IPatientService.java`, `service/impl/PatientServiceImpl.java`
* `controller/PatientController.java`
* `src/test/java/com/mitocode/controller/PatientControllerTest.java` (new)

Frontend (all new):

* `model/patient.ts`
* `services/patient.service.ts`
* `store/patient.store.ts`, `store/patient-edit.store.ts`
* `pages/forms/patient.form.ts`
* `pages/patient/patient.component.{ts,html,css}`
* `pages/patient/patient-edit/patient-edit.component.{ts,html,css}`
* `pages/patient/patient.component.spec.ts`
* Route entries in `app.routes.ts`

Reuse `ICRUD`, `CRUDImpl` and `IGenericRepo` in the backend, and `GenericService` and the shared `ConfirmDialogComponent` in the frontend. Do not modify shared abstractions.

## Frontend Behaviour

* The table shows `idPatient`, `firstName`, `lastName`, `dni`, `phone`, `email` and the actions. `address` appears in the form only.
* The Edit and `+` buttons navigate to `edit/:id` and `new`; they do not open a dialog. The form renders in a `<router-outlet>` above the table, as in `Exam`.
* The form shows every field, with `idPatient` disabled.
* `OK` and `cancel` both return to `/pages/patient`. Saving also reloads the list and shows a notification.
* A failed delete, such as the `409` above, shows a notification and leaves the list unchanged.

## Acceptance Criteria

* [x] The five endpoints respond as described in the contract. - covered by `PatientControllerTest` (MockMvc slice with a mocked repository) and called on the running app against in-memory H2; **not exercised against PostgreSQL**.
* [x] A request that breaks a Data Model rule is rejected with `400`. - `PatientControllerTest` covers 19 invalid values on both `POST` and `PUT`, plus the accepted boundaries. One invalid `POST` also returned `400` on the running app against H2. Blank and non-digit values are still accepted, see Open Points.
* [x] A request without the optional `address` and `email` is accepted. - covered with the keys missing and with explicit `null`. The explicit `null` request also ran on the app against H2, and the fields read back absent.
* [x] Creating returns `201` with a `Location` header. - covered by `PatientControllerTest`, and on the app against H2. A client-sent id was ignored and created a new row.
* [x] A missing id returns the standard not-found response. - covered by `PatientControllerTest` for `GET`, `PUT` and `DELETE`, and on the app against H2 for the same three.
* [x] Deleting a patient that has consults returns `409` and keeps the patient. - `PatientControllerTest` only proves the exception-to-`409` path, because its repository is a mock. On the app against H2, with a real `fk_consult_patient` row, `DELETE` returned `409` and a later `GET` returned the patient. **Not exercised against PostgreSQL.**
* [x] `GET` returns all DTO fields populated, and `POST` / `PUT` persist all of them. - all seven fields asserted in `PatientControllerTest` in both directions, and read back with `GET` after `POST` and `PUT` on the app against H2. **Not exercised against PostgreSQL rows.** A `GET` omits `address` and `email` when they are null, see Deviations.
* [x] The list screen shows patients with filter, pagination and sorting. - covered by `patient.component.spec.ts` (jsdom with mocked HTTP). Headless Chrome rendered the list from the real backend with the seven columns and three rows; **filter, pagination and sorting not exercised in a browser**.
* [x] The create/edit screen creates and edits through the child routes, and the list refreshes afterward. - covered by `patient.component.spec.ts` (jsdom with mocked HTTP). Headless Chrome rendered `new` and `edit/1`; **saving and the refresh not exercised in a browser**.
* [x] The form blocks invalid values, and the save button stays disabled until they are fixed. - covered by `patient.component.spec.ts` for 15 invalid values, each one then fixed; **not exercised in a browser**.
* [x] Delete asks for confirmation first. - uses the shared `ConfirmDialogComponent`. `patient.component.spec.ts` covers cancelling and confirming; **not exercised in a browser**.
* [x] A failed delete shows a notification. - covered by `patient.component.spec.ts` with a mocked `409`: the notification shows, no reload is requested and the rows stay. **Not exercised in a browser.** CORS headers on a real `409` were confirmed with `curl`.
* [x] The route renders the screen, and the layout's Patient link reaches it. - `patient.component.spec.ts` clicks the Patient button of the real `LayoutComponent` in jsdom. Headless Chrome rendered `/pages/patient` by direct URL; **the layout link was not clicked in a browser**.
* [x] Backend compiles and frontend builds. - both run in this session, see Verification below.

## Open Points

Both are **still open**: neither was chosen during implementation. The DTO was not changed, the frontend form mirrors it, and tests in both projects record the current behaviour so that a decision changes them on purpose.

* **Blank values.** `PatientDTO` uses `@NotNull`, not `@NotBlank` as `SpecialtyDTO` does, so a value such as three spaces passes as `firstName`.
* **Digits only.** The DTO comments describe `dni` and `phone` as digits, but only the length is validated, so `abcdefgh` passes as `dni`.

---

# Part 2 - Verification and Deviations

## Verification

Checked boxes in Part 1 mean the criterion is met and covered by a build or an automated test. Each one states what also ran at runtime. No request wrote to the project's PostgreSQL database.

Environment: `JAVA_HOME` was not set in the session, so the Maven commands ran with `JAVA_HOME` pointing to `corretto-25.0.4.1` for that process only. The user's IntelliJ backend was running on port 8080 from this project, so `clean` and the full test run used a temporary copy of `pom.xml`, the wrapper and `src`, to avoid deleting `target/classes` under it. No database config or credentials were changed.

### Compiled / built

| Command | From | Result |
| --- | --- | --- |
| `./mvnw clean package -DskipTests` | temporary copy of `mediapp-backend` | `BUILD SUCCESS`, jar created |
| `npm run build` | `mediapp-frontend` | Exit 0. Warning: initial bundle 890.79 kB over the 500 kB budget, below the 1 MB error limit |

### Automated tests

| Command | From | Result |
| --- | --- | --- |
| `./mvnw test -Dtest=PatientControllerTest` | `mediapp-backend` | 60 run, 0 failures |
| `./mvnw test` | temporary copy of `mediapp-backend` | 79 run, 0 failures: `PatientControllerTest` 60, `SpecialtyControllerTest` 18, `MediappBackendApplicationTests` 1 |
| `npm test -- --watch=false` | `mediapp-frontend` | **Exit 1.** 45 run, 43 passed, 2 failed: `patient.component.spec.ts` 33/33, `specialty.component.spec.ts` 10/10, `app.spec.ts` 0/2 |

* `PatientControllerTest` uses the real controller, service, `CRUDImpl`, mapper and exception handler. Only the repository is a mock, so no SQL ran in it.
* `contextLoads` connected to the configured PostgreSQL database and started the full context. It only proves startup; no request was sent.
* `patient.component.spec.ts` runs in jsdom with mocked HTTP and the real `app.routes.ts`. It proves the component logic, not rendering in a real browser or real backend calls.
* To confirm the spec can fail, three behaviours were broken on purpose and then restored: filling in the missing optional fields in `PatientForm.path`, the filter predicate, and the delete error handler. Six Patient tests failed.
* The two `app.spec.ts` failures are not related to this feature; they are the same two recorded in `specialty-crud`.

### Exercised at runtime

**Backend against a real, but different, database.** The compiled app ran on port 18080 against an in-memory H2 2.3.232 database, with the schema created by Hibernate and a seed of one consult. The H2 driver was added to the classpath for that run only; `pom.xml` was not changed. This was a manual `curl` run, so it is not repeatable from the repository.

| Request | Result |
| --- | --- |
| `GET /v1/patients`, `GET /v1/patients/2` | `200`; the patient without optionals has no `address` or `email` keys |
| `GET`, `PUT`, `DELETE` with id `99` | `404` + `CustomErrorTemplate` |
| `POST` with a client id of `1` | `201`, `Location` ending in `/3`; `GET /3` returns every field and patient `1` is unchanged |
| `POST` with `address` and `email` null | `201`, read back without them |
| `POST` with invalid values | `400`, message lists `firstName`, `dni`, `phone` and `email` |
| `PUT /3` | `200`; a later `GET` returns the seven updated fields |
| `DELETE /1`, which has a consult | `409`, message `DATA INTEGRITY VIOLATION`, no SQL exposed; a later `GET /1` returns `200` |
| `DELETE /4`, without consults | `204`; a later `GET /4` returns `404` |
| `OPTIONS` preflight and `DELETE` with `Origin: http://localhost:4200` | `Access-Control-Allow-Origin` present, including on the `409` |

**Frontend in a real browser, reads only.** Headless Chrome loaded the dev server on port 4200, which called the backend on port 8080 and its configured PostgreSQL database. Only `GET` requests were sent.

| Route | Result |
| --- | --- |
| `/pages/patient` | Headers `ID, FIRST NAME, LAST NAME, DNI, PHONE, EMAIL, ACTIONS`, three rows, no load error, so CORS works for `GET` |
| `/pages/patient/new` | Form with seven inputs |
| `/pages/patient/edit/1` | Form with seven inputs, one disabled |

### Not exercised at runtime

* No write reached PostgreSQL, so `POST`, `PUT`, `DELETE` and the `409` were not proven on that engine. H2 and PostgreSQL both enforce the foreign key that Hibernate generates, but only H2 was run.
* In a browser: saving, cancelling, filter, pagination, sorting, the confirm dialog, the snackbar, a failed delete, the layout link and the visual result.
* The real data had no patient without optional fields, so the fix for that case ran only in jsdom. The API side of it ran on H2.
* That `/pages/patient/edit/1` shows the patient's values in the browser. Only the form structure was checked.

## Audit of the existing backend

No production backend code was changed. `PatientControllerTest.java` is the only backend file added.

| Check | Finding |
| --- | --- |
| `setIdPatient` | Lombok generates it from `idPatient`, with an `Integer` parameter. `CRUDImpl.update` finds it by reflection, and the test asserts the path id wins over the body id. |
| `defaultMapper` | Plain `new ModelMapper()`, with no skip-null or strict settings. All seven fields map in both directions. |
| DTO validation | Matches the Data Model table, including the 3, 70, 8, 9, 150 and 55 limits. |
| Entity columns | Lengths and nullability agree with the DTO. |
| Controller | Status codes and the `Location` header match the Contract. |
| `409` on delete | `CRUDImpl.delete` calls `findById` and then `deleteById`. The violation is raised at commit inside the repository call and reaches the existing `DataIntegrityViolationException` handler as such. `Patient` has no relation to `Consult`, so nothing cascades. |

## Deviations

* **Missing optional fields.** `PatientDTO` has `@JsonInclude(NON_NULL)`, so a patient without `address` or `email` comes back without those keys. Copying `path()` from `ExamForm` would leave them out of the model, and the edit form fails because Signal Forms needs every field. `PatientForm.path` fills them with an empty string. This differs from `Exam`.
* **Empty optionals are sent as `null`.** `PatientForm.value` turns an empty `address` or `email` into `null`, so the database does not store empty strings. The backend accepts both.
* **Filter.** The default `MatTableDataSource` filter searches every property, including `address`, so a row could match on a value the table does not show. `PatientComponent` limits it to the visible columns. `Exam` and `Specialty` use the default.
* **Delete and save errors.** `Exam` has no error path in either flow: its `delete` uses `tap` only, and a failed `DELETE` shows nothing. `Patient` uses the `Specialty` shape, with `error` callbacks. A failed save also shows a notification and stays on the form, which Part 1 did not ask for.
* **Store.** `$patients` follows `SpecialtyStore`, not `ExamStore`, because `value()` throws when the resource is in error. The screen shows a load error instead.
* **Message language.** Notifications, validation hints and the load error on this screen are in Spanish (`CREADO`, `ACTUALIZADO`, `ELIMINADO`, `NO SE PUDO GUARDAR`, `NO SE PUDO ELIMINAR`), following the project rule. `Exam` and `Specialty` show them in English, so the screens differ. Labels such as column headers stay in English to match them.
* **Extra endpoint.** `GET /v1/patients/hateoas/{id}` is outside the contract. It comes from the `Exam` shape, has no test, and was left in place.
* **Extra tests.** `findByIdOmitsOptionalFieldsWhenNull`, the Open Points tests in both projects and the failed-save test go beyond the criteria. The `Layout Patient link` test sits in `patient.component.spec.ts`.
* **`PUT` replaces the whole row.** A `PUT` without `address` or `email` clears them. This is the standard `CRUDImpl.update` behaviour, and the form always sends all fields.
* **`app.spec.ts` is left failing.** It is scaffold code outside this feature. Until it is fixed, `npm test` exits 1.
