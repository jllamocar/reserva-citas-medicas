# Report Query — Search Consults

| | |
| --- | --- |
| **Status** | Implemented. Both projects compile; covered by unit and slice tests. **Not exercised against PostgreSQL or in a browser.** |
| **Date** | 2026-11-04 |
| **Scope** | `mediapp-backend` + `mediapp-frontend` |
| **Affects** | `ConsultController`, `IConsultService`, `ConsultServiceImpl`, `IConsultRepo`, `ResponseExceptionHandler`, new `InvalidDateRangeException`; `ConsultService`, `app.routes.ts`, new `ConsultSearchComponent`, `ConsultDetailsDialogComponent`, `ConsultSearchForm`, `ConsultSearchStore`, `ConsultSearchCriteria`, `SpanishPaginatorIntl` |

> Part 1 is the specification as finally agreed. Part 2 records what was verified and what changed on the way.

---

# Part 1 — Specification

## Problem

The sidenav has a **Search** item pointing at `/pages/search`, but `app.routes.ts` has no such route, so
it does nothing. There is also no way to find a past consult: `GET /v1/consults` returns everything.

## Goal

A page at `/pages/search` that finds consults by patient (DNI, full name) or by date range and shows
them in a table, backed by a read-only search endpoint.

## Scope

In scope:

* `GET /v1/consults/search` on the existing `ConsultController`.
* Lazy page at `pages/search`, reached from the **existing** Search item. No new menu entry.
* Loading, empty and error states.

Out of scope:

* Charts, PDF or any file export, new reporting dependencies.
* Filtering by medic. Medic is a results column only.
* Sorting the grid, and server-side pagination.
* Fixing the dead **Report** item (`/pages/report` has no route either).

## Layout

The page follows `.agents/features/report-query/resources/plantillaSearch.png`:

```
Search consults
[ Patient data ] [ Dates ]              (tabs)
DNI
FULL NAME
                               [Search]
PATIENT | MEDIC | DATE | ACTIONS
...     | ...   | dd/MM/yyyy HH:mm | [View Details]
```

* The page uses the app's default Material theme and filled fields, not the `consult-design-theme`.
* The Dates tab was not in the image. It has one `DATE RANGE` field with a single range calendar (`mat-date-range-picker`) and its own `Search`, in the same style. The user asked for one calendar instead of two. Picking the second day closes the calendar; there are no Apply or Cancel buttons.
* Empty, error, validation and paginator text stays in Spanish.
* The result count is not in the image, so with results it is visually hidden and only announced by
  screen readers. The empty state stays visible.
* The paginator appears only when there are more than 10 results.

## Decisions

**Each tab searches independently.** Each `Search` button sends only its own tab's fields, and both
fill the same grid. Searching by patient and date together is therefore not possible from the UI, even
though the endpoint accepts it. An invalid date range does not block the patient tab.

**The Dates tab has its own `Search` button.** The user confirmed separate buttons.

**`View Details` opens a read-only dialog.** The image shows the button but not its behaviour. The dialog
shows number, patient, medic, date, diagnosis and treatment from the `ConsultDTO` already loaded, and the
consult's exams from `GET /v1/consults/{id}/exams`, requested when it opens. If the exams fail, the rest
of the dialog stays usable. `ConsultDTO` was left unchanged so the search does not load exams per row.

**No filters means all consults,** newest first. This applies to the endpoint and to an empty tab.
There is no search on page load: the first request happens when the user presses `Search`.

**DNI and full name match partially.** `DNI` is a substring of the patient's DNI. `Full name` is a
case-insensitive substring of `firstName + ' ' + lastName`, so it can span both, in that order.
Surrounding and repeated spaces are ignored. It is not accent-insensitive (`Perez` does not find
`Pérez`), and `Perez Juan` does not find `Juan Perez`.

**The date range is inclusive of the whole `to` day.** `consultDate` is a `LocalDateTime`, so the query
is `>= from 00:00` and `< (to + 1 day) 00:00`.

**`LOCATE`, not `LIKE`.** A `%` or `_` typed by the user is literal text, so nothing needs escaping.

**Text filters are never `null` in the query; the empty string means "no filter".** See Deviations:
this is required on PostgreSQL. `LOCATE('', text)` is `1`, so `""` does not restrict. This relies on
`dni`, `first_name` and `last_name` being `NOT NULL`, which they are.

**`from > to` uses the project's exception pattern.** `InvalidDateRangeException`, thrown by the service
and mapped in `ResponseExceptionHandler` to a `400` `CustomErrorTemplate`, exactly as
`InvalidPhotoException` is mapped to `415`. The frontend blocks the same case before calling.

**The response reuses `ConsultDTO`.**

**Route `pages/search`, folder `pages/consult-search/`.** The route matches the existing menu link. The
folder names the feature.

## Contract

```
GET /v1/consults/search?from=2026-11-01&to=2026-11-04&dni=1234&fullName=juan%20perez
```

| Param | Type | Notes |
| --- | --- | --- |
| `from` | `yyyy-MM-dd` | Optional. Start of that day, inclusive |
| `to` | `yyyy-MM-dd` | Optional. End of that day, inclusive |
| `dni` | text | Optional. Substring. Blank means no filter |
| `fullName` | text | Optional. Case-insensitive substring. Blank means no filter |

Filters combine with AND. The response is `ConsultDTO[]`, ordered by `consultDate` then `idConsult`,
both descending. `/search` does not collide with `/{id}`: a literal route takes priority.

| Situation | Response |
| --- | --- |
| Matches, or no filters | `200` with the list |
| No matches | `200` with `[]` |
| `from` after `to` | `400` `CustomErrorTemplate`, message `FROM DATE IS AFTER TO DATE` |
| `from` equal to `to` | `200`: that single day |
| Malformed date | `400`, empty body (Spring's own handling) |

Exams of a consult:

```
GET /v1/consults/7/exams
```

| Situation | Response |
| --- | --- |
| Consult with exams | `200` with `ExamDTO[]`, ordered by name |
| Consult without exams | `200` with `[]` |
| Consult does not exist | `404` `CustomErrorTemplate` |

## Expected Files

Backend, under `src/main/java/com/mitocode/`:

* `controller/ConsultController.java`, `service/IConsultService.java`, `service/impl/ConsultServiceImpl.java`
* `repository/IConsultRepo.java`
* `exception/InvalidDateRangeException.java` (new), `exception/ResponseExceptionHandler.java`
* `src/test/java/com/mitocode/controller/ConsultSearchTest.java` (new)

Frontend, under `src/app/`:

* `app.routes.ts`, `services/consult.service.ts`
* `model/consult-search-criteria.ts`, `store/consult-search.store.ts`, `pages/forms/consult-search.form.ts` (new)
* `pages/consult-search/` (new): component `.ts`, `.html`, `.css`, `.spec.ts`, `consult-details-dialog.component.ts`, `spanish-paginator-intl.ts`

`pages/layout/layout.component.html` is deliberately unchanged.

## Accessibility

* Tabs use the `tablist` / `tabpanel` roles of `mat-tab-group`.
* English text carries `lang="en"`; the host declares `lang="es"`.
* Each `View Details` button has an `aria-label` naming the patient and date, since all rows share the text.
* Results use a `role="status"` region that is always in the DOM. Failures use `role="alert"`.
* Submitting an invalid date moves focus to the first invalid input.

---

# Part 2 — Implementation

## Deviations from Part 1 as first briefed

The brief changed three times. The final state is what Part 1 describes.

* **Route.** First briefed as a new `pages/consult-search` route plus a menu entry. Changed by the user
  to `pages/search` with no new entry, because that item already exists and did nothing.
* **Filters.** First briefed as `idPatient` and `idMedic` selects in one form with a "Limpiar" button.
  Replaced by the user's exact layout: DNI and full name, no medic filter, two independent frames.
  "Limpiar" was removed because it is not in the layout.
* **Template.** The two frames, the header card, the green theme and the Spanish grid headers were
  replaced by the layout in `plantillaSearch.png`: tabs, filled fields, `PATIENT | MEDIC | DATE | ACTIONS`
  and `View Details`. The specialty column and its `GET /v1/specialties` call were removed, so the page
  no longer loads the catalog. The date now shows the time.
* **Null text parameters.** The first version used `CAST(:dni AS String) IS NULL OR LOCATE(...)`. It
  passed every H2 assertion, but the Hibernate bind trace showed the null strings bound as
  `JAVA_OBJECT`, which PostgreSQLDialect sends as `bytea`, leading to
  `function lower(bytea) does not exist` on any search with an empty text filter. Replaced by the empty
  string. The trace now shows `VARCHAR`. **H2 cannot reproduce this failure, so this reasoning has not
  been confirmed on a real PostgreSQL.**

## Build and Tests

Compiled or built:

| Check | Result |
| --- | --- |
| Backend `./mvnw -o package -DskipTests` | Success. Tests skipped in this command |
| Frontend `ng build --configuration development` | Success, also after the template change |
| Frontend `npm run build` (production) | **Fails on a budget error that predates this feature**, see below |

`./mvnw clean` was **not** run. The user's backend runs from IntelliJ out of `target/classes`, and ports
8080 and 4200 were in use by the user's own processes, which were left alone. `JAVA_HOME` is not set in
this environment; commands set it per call to `~/.jdks/corretto-25.0.4.1`.

Exercised with tests, no database and no browser:

| Suite | Result |
| --- | --- |
| `ConsultSearchTest` (new, `@WebMvcTest` with a mocked repository) | 15 of 15 pass, 3 of them for the exams endpoint |
| Backend, the five DB-free controller test classes | 164 of 167 pass. Run before the exams endpoint, not repeated since |
| Frontend `ng test --watch=false`, after the range picker change | 53 of 55 pass, 26 of them in this feature, including a range picked by clicking the calendar |

The JPQL itself was exercised once in a throwaway copy outside the repository (H2 2.3.232 in PostgreSQL
mode, with Hibernate's `PostgreSQLDialect`): 14 scenarios covering millisecond date boundaries, partial
DNI, case-insensitive name across first and last name, `%` and `_` as literals, combined filters, and no
duplicate rows from the details join. H2 was **not** added to `pom.xml`.

Failures that predate this feature, confirmed by a baseline run before any change:

* `MedicPhotoUploadTest`: 3 failures.
* `app.spec.ts`: 2 failures, `No provider found for ActivatedRoute`.
* Production build: initial bundle 1.15 MB against the 1 MB budget. A copy without this feature also
  fails, 150.89 kB over. With it, 152.90 kB over, about 2 kB from the route table and service. The page
  itself is a separate 23.51 kB lazy chunk.

The exams query was exercised the same way, in a throwaway copy with H2 2.3.232 in PostgreSQL mode: the
full application context booted, and the query returned only that consult's exams, ordered by name.

`MediappBackendApplicationTests` was not run: it needs a reachable database.

## Not Verified

* The query on a real PostgreSQL, in particular an empty-text search and the `bytea` reasoning above.
* The page in a real browser: match against the image, keyboard flow, datepicker, dialog, narrow screens.
* AXE. No automated accessibility check was run; the rules were applied by construction only.

## Pending

* Restart the backend to pick up `GET /v1/consults/{id}/exams`, then run the first two checks above.
* Decide whether to fix the existing bundle budget failure and the dead **Report** menu item.
