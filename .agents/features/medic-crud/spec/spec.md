# Medic CRUD

| |                                                     |
| --- |-----------------------------------------------------|
| **Status** | Draft — not implemented |
| **Date** | 2026-11-04 |
| **Scope** | `mediapp-backend` + `mediapp-frontend`              |
| **Reference** | `Exam` vertical (backend), `Exam` screen (frontend), `specialty-crud` and `patient-crud` (spec and tests) |

> Part 1 is the specification. Part 2 records what was verified and the deviations.

---

# Part 1 - Specification

## Goal

A complete CRUD for `Medic`: REST endpoints in the backend and a management screen in the frontend, following the patterns already established in the project.

## Current State

* Backend: the whole vertical exists (entity, DTO, repository, service, controller, `medicMapper`). Audit it against this spec and fix real gaps only; do not regenerate it. It has no controller test.
* Frontend: nothing exists except the `/pages/medic` link in `pages/layout/layout.component.html`, which currently leads to no registered route.

## Scope

In scope:

* Audit of the existing backend vertical, plus a controller test.
* Frontend screen: list with filter, pagination and sorting, plus create/edit child routes (same shape as `Exam`) and delete confirmation.
* A specialty selector in the form, fed by the existing `GET /v1/specialties`.
* Route `/pages/medic` registered in the app routes.

Out of scope:

* Search, reports, or any bulk operation.
* Photo upload or preview. `photo` is a plain text value.
* Changes to the `Specialty` vertical.

## Data Model

| Entity field | Type | Rules | DTO field |
| --- | --- | --- | --- |
| `idMedic` | `Integer` | identity, generated | `idMedic` |
| `specialty` | `Specialty` (`@ManyToOne`) | required, must exist | `idSpecialty` (`Integer`) |
| `firstName` | `String` | required, min 3, max 70 | `primaryName` |
| `lastName` | `String` | required, min 3, max 70 | `surname` |
| `cmp` | `String` | required, min 3, max 12 | `cmpMedic` |
| `photoUrl` | `String` | optional, max 250 | `photo` |

The DTO field names differ from the entity field names, and `idSpecialty` crosses the relation. `medicMapper` declares both directions; confirm that each field really maps in **both** directions before assuming it does.

## Contract

```
GET    /v1/medics        -> 200 OK + MedicDTO[]
GET    /v1/medics/{id}   -> 200 OK + MedicDTO
POST   /v1/medics        -> 201 Created + Location header
PUT    /v1/medics/{id}   -> 200 OK + MedicDTO
DELETE /v1/medics/{id}   -> 204 No Content
```

Request and response bodies are `application/json`. A missing medic id returns the project's standard not-found response. So does a `POST` or `PUT` with an `idSpecialty` that does not exist. Deleting a medic that has consults breaks `fk_consult_medic` and returns the `409` from `ResponseExceptionHandler`.

## Expected Files

Backend (already present, audit only):

* `model/Medic.java`
* `dto/MedicDTO.java`
* `repository/IMedicRepo.java`
* `service/IMedicService.java`, `service/impl/MedicServiceImpl.java`
* `controller/MedicContoller.java`
* `medicMapper` in `config/MapperConfig.java`

Backend (new):

* `src/test/java/com/mitocode/controller/MedicControllerTest.java`

Frontend (new):

* `model/medic.ts`, mirroring `MedicDTO`
* `services/medic.service.ts`
* `store/medic.store.ts`, `store/medic-edit.store.ts`
* `pages/forms/medic.form.ts`
* `pages/medic/medic.component.{ts,html,css}`, `pages/medic/medic.component.spec.ts`
* `pages/medic/medic-edit/medic-edit.component.{ts,html,css}`
* Route entries in `app.routes.ts`

Reuse `ICRUD`, `CRUDImpl` and `IGenericRepo` in the backend, and `GenericService` and `SpecialtyService` in the frontend. Do not modify shared abstractions.

## Frontend Behaviour

* The table shows `idMedic`, the specialty name, `primaryName`, `surname`, `cmpMedic` and the actions. `photo` appears in the form only.
* `MedicDTO` carries only `idSpecialty`, so the screen resolves the name from the specialties list. If the name cannot be resolved, the row shows the id. The filter and the sort use the same value the row shows.
* The Edit and `+` buttons navigate to `edit/:id` and `new`; they do not open a dialog. The form renders in a `<router-outlet>` above the table, as in `Exam`.
* The form shows every field, with `idMedic` disabled. The specialty is a `mat-select`, the first one in the project, so `MatSelectModule` must be imported.
* `photo` can be missing in a response, because `MedicDTO` omits null values. The form treats that as empty, and an empty `photo` is sent as `null`.
* `OK` and `cancel` both return to `/pages/medic`. Saving also reloads the list and shows a notification.
* A failed delete, such as the `409` above, shows a notification and leaves the list unchanged.

## Acceptance Criteria

* [ ] The five endpoints respond as described in the contract.
* [ ] A request that breaks a Data Model rule is rejected with `400`.
* [ ] A request without the optional `photo` is accepted.
* [ ] A `POST` or `PUT` with a missing or non-existent specialty is rejected, and no row changes.
* [ ] Creating returns `201` with a `Location` header.
* [ ] A missing id returns the standard not-found response on `GET`, `PUT` and `DELETE`.
* [ ] Deleting a medic that has consults returns `409` and keeps the medic.
* [ ] `GET` returns all DTO fields populated, and `POST` / `PUT` persist all of them.
* [ ] The list screen shows medics with filter, pagination and sorting, including the specialty name.
* [ ] The create/edit screen creates and edits through the child routes, and the list refreshes afterward.
* [ ] The edit form preselects the medic's current specialty.
* [ ] The form blocks invalid values, and the save button stays disabled until they are fixed.
* [ ] Delete asks for confirmation first.
* [ ] A failed delete shows a notification.
* [ ] The route renders the screen, and the layout's Medic link reaches it.
* [ ] Backend compiles and frontend builds.

## Open Points

Decide these before or during implementation. If one stays undecided, keep the current behaviour and record it in tests.

* **Blank values.** `MedicDTO` uses `@NotNull`, not `@NotBlank` as `SpecialtyDTO` does, so three spaces pass as `primaryName`, `surname` or `cmpMedic`. `patient-crud` left the same question open.
* **Missing specialty status.** `@NotNull` should reject a missing `idSpecialty` with `400` before `MedicServiceImpl.findSpecialty` runs, and a non-existent one returns `404`. Confirm that `404` is the wanted answer for a bad reference in a request body.
* **Duplicate `cmp`.** The entity has no unique constraint on `cmp`, so two medics can share one.
* **Controller name.** The class is spelled `MedicContoller`. Renaming it is a separate cleanup, and this spec keeps the real name.

---

# Part 2 - Verification and Deviations

To be completed after implementation.

## Verification

Separate what was compiled or built, what automated tests covered, and what was exercised at runtime.

## Deviations

None recorded yet.

* The Edit and `+` buttons no longer use child routes: the form opens in a `MatDialog`. See `fix-dialog.md`, which supersedes the Frontend Behaviour and Acceptance Criteria points it lists.
