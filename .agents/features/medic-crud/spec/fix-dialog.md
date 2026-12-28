# Medic CRUD - Fix: Edit Form in a Dialog

| | |
| --- | --- |
| **Status** | Implemented — one acceptance criterion open (focus after a successful edit); real writes not exercised |
| **Date** | 2026-11-04 |
| **Scope** | `mediapp-frontend` |
| **Reference** | `medic-crud/spec/spec.md`, `medic-photo-upload/spec/spec.md`, `ConfirmDialogComponent` and `specialty.component.spec.ts` (dialog usage and tests) |

> Part 1 is the specification. Part 2 records what was verified and the deviations.

---

# Part 1 - Specification

## Goal

Create and edit a medic from a `MatDialog` opened over the list, without navigating.

## Current State

The form is `MedicEditComponent`. It is reached through the child routes `new` and `edit/:id` of `/pages/medic`, and it renders in a `<router-outlet>` above the table. The list component already injects `MatDialog` for the delete confirmation.

## Supersedes

This fix replaces two points of `medic-crud/spec/spec.md`:

* Frontend Behaviour: "The Edit and `+` buttons navigate to `edit/:id` and `new`; they do not open a dialog. The form renders in a `<router-outlet>` above the table, as in `Exam`."
* Acceptance Criteria: "The create/edit screen creates and edits through the child routes, and the list refreshes afterward."

The rest of that spec and all of `medic-photo-upload` stay in force.

## Scope

In scope:

* Opening `MedicEditComponent` in a dialog for create and edit.
* Removing the medic child routes.
* Adapting the medic tests.

Out of scope:

* `Exam`, `Specialty` and `Patient`, which keep their routes.
* The backend and the multipart contract.
* `MedicForm`, `MedicService`, `MedicStore`, `MedicEditStore` and `ConfirmDialogComponent`.
* Validation rules and photo upload behaviour.

## Decisions

**`MedicEditComponent` becomes the dialog content.**
It is reused as is, with no rename and no new component.

**The `new` and `edit/:id` medic routes are removed.**
The form is replaced, not duplicated. There is no wildcard route, so an old URL typed by hand produces a router error. Nothing in the app links to those URLs once the list is changed.

**The dialog receives only the id.**
`MAT_DIALOG_DATA` is `{ id: number | null }`, not the table row. `MedicRow` carries `specialtyName`, which would end up in the payload. The form keeps loading the medic with `GET /v1/medics/{id}` through `MedicEditStore`.

**`MedicComponent` passes its own `Injector` to `dialog.open`.**
`MatDialog` creates the component in the overlay, outside the component tree. `MedicStore` and `SpecialtyStore` are provided at `MedicComponent` level, so without this they do not resolve (`NullInjectorError`).

**`MedicForm` and `MedicEditStore` stay in the `providers` of `MedicEditComponent`.**
Each opening gets a new instance, so it starts with clean state.

**Escape and a backdrop click count as cancel.**
This is the default `MatDialog` behaviour, and the delete confirmation works the same way.

## Frontend Behaviour

* `+` opens an empty dialog titled `New medic`.
* `Edit` opens the dialog titled `Edit medic` and loads that medic.
* The URL stays at `/pages/medic` the whole time.
* A successful save reloads the list, shows the notification and closes the dialog.
* A failed save keeps the dialog open with the entered values, and shows the backend message in the snackbar.
* `cancel` closes the dialog with no request and no reload.
* Photo selection, preview and validation work as they do today.

## Expected Files

All paths are under `mediapp-frontend/src/app/`.

* `app.routes.ts`: remove the medic `children` and the `MedicEditComponent` import.
* `pages/medic/medic.component.ts`:
  * Add `openDialog(id: number | null = null)`, which calls `this.dialog.open(MedicEditComponent, { data: { id }, injector, width: '560px', maxWidth: '95vw' })`.
  * Remove `RouterOutlet` and `RouterLink`.
  * Adjust the comment about the child form.
* `pages/medic/medic.component.html`: remove `<router-outlet>`. `Edit` and `+` use `(click)`.
* `pages/medic/medic-edit/medic-edit.component.ts`:
  * Inject `MAT_DIALOG_DATA` and `MatDialogRef`, and import `MatDialogModule`.
  * Remove `ActivatedRoute`, `Router`, `RouterLink`, `toSignal` and `$params`.
  * Replace `router.navigate` with `dialogRef.close()`.
* `pages/medic/medic-edit/medic-edit.component.html`:
  * Add `<h2 mat-dialog-title>`, which gives the dialog its accessible name.
  * Put the fields in `<mat-dialog-content>` and the buttons in `<mat-dialog-actions align="end">`.
  * Keep all of it inside the `<form>`, so `OK` still submits.
  * `cancel` uses `mat-dialog-close`.
* `pages/medic/medic-edit/medic-edit.component.css`: minimal adjustments only if needed.
* `pages/medic/medic.component.spec.ts`: see Tests.

## Tests

`medic.component.spec.ts` currently navigates to `/pages/medic/new` and `/pages/medic/edit/1`, and searches `host()` with `app-medic-edit`. It has to change as follows:

* Open the dialog by clicking, and search inside `.cdk-overlay-container`, as `specialty.component.spec.ts` does. Call `dialog.closeAll()` in `afterEach`.
* `By.directive(MedicEditComponent)` does not reach the overlay. Get `MedicForm` from `dialog.openDialogs[0].componentRef.injector`.
* In `stays on the form and shows the backend message...`, replace the `router.url` assertion with `dialog.openDialogs.length === 1`.

New cases:

* `+` opens the dialog.
* `Edit` opens the dialog and requests `GET` by id.
* `cancel` closes the dialog with no request.
* A successful save closes the dialog.
* The URL does not change.

## Acceptance Criteria

* [x] `+` and `Edit` open the dialog without changing the URL.
* [x] `Edit` loads the medic and preselects its specialty.
* [x] Create and edit still work with and without a photo, and the payload does not include `specialtyName`.
* [x] A successful save closes the dialog, reloads the list and shows the notification.
* [x] A failed save keeps the dialog open, with the message visible above the dialog.
* [x] `cancel`, Escape and a backdrop click close the dialog with no request.
* [x] Reopening the dialog keeps no previous values or file.
* [x] The medic `new` and `edit/:id` routes no longer exist.
* [ ] The dialog has an accessible title, and focus returns to the button that opened it.
* [x] The frontend builds and the medic tests pass.

## Open Points

* **Accidental backdrop click.** It discards what was entered. If that becomes a problem, use `disableClose: true`.
* **Load failure.** The form shows no message when `GET /v1/medics/{id}` fails. The route version had the same gap.
* **To confirm in a browser.** The snackbar must appear above the dialog, and the width must work on a phone.

---

# Part 2 - Verification and Deviations

Implemented on 2026-11-04. Ticked criteria were covered as stated below; the one unticked criterion is explained under Runtime.

## Verification

### Compiled and built

* `npm run build` from `mediapp-frontend/` succeeds. Initial total 904.24 kB (904.16 kB before). The 500 kB budget warning already existed and is unchanged in kind.
* The backend was not touched and was not rebuilt.

### Automated tests (jsdom, HTTP mocked with `HttpTestingController`)

* `npx ng test --watch=false`: 27 of 29 pass. Medic 17 of 17, Specialty 10 of 10. The 2 failures are `app.spec.ts` (`NG0201`, `ActivatedRoute`), the same ones as before this fix.
* All medic tests open the dialog by clicking and search inside `.cdk-overlay-container`.
* `OK` is clicked in the tests, so submitting from `mat-dialog-actions` inside the `<form>` is covered.
* Covered in jsdom: the `+` and `Edit` dialogs, the URL, the title and `aria-labelledby`, the `GET` by id, specialty preselection, create and edit with and without a file, the exact payload, save success and failure, `cancel`, backdrop, Escape, reopening, and the removed routes.
* Injector proof: with `injector` temporarily removed from `dialog.open`, 12 medic tests failed with `NG0201: No provider found for _MedicStore`. It was restored afterwards.

### Runtime (real browser)

Headless Chrome (CDP, temporary profile), against the running `ng serve` on 4200 and the running backend on 8080. Mouse clicks and the Escape key were real input events.

`GET` requests reached the real backend. No write reached it: the 3 `PUT` requests were answered by the test script with a fake 502 or 200, and the CORS preflight was answered the same way. **Real persistence and a real photo upload were not exercised, in any form of create or edit.**

| Check | Result |
| --- | --- |
| `Edit` with real data | Loads the medic, specialty preselected, URL stays at `/pages/medic` |
| Layout at 1280x800 | Fields stacked at full width (512 of 560 px), buttons on one row, no scroll needed |
| `.cancel-button` | Red with white text in the overlay: it is global in `src/styles.css` |
| Scroll at 1280x480 and 375x667 | `mat-dialog-content` scrolls, and title and actions stay visible |
| Phone 375x667 | Dialog 356 px wide (95vw), no horizontal page scroll |
| Failed save (fake 502) | Dialog stays open, values kept, message shown. At phone width the snackbar overlaps the dialog and is the top element at that point |
| Successful save (fake 200) | Dialog closes, list reloads, `UPDATED` shown |
| Focus after Escape and backdrop (opened with `+`) | Returns to the `+` button |
| Focus after `cancel` (opened with `Edit`) | Returns to the `Edit` button |
| Focus after a successful save from `Edit` | **Lost to `<body>`** |

The title criterion is met (`aria-labelledby` points at the `h2`). The focus criterion stays unticked because of the last row: the reload recreates the table rows, so the `Edit` button that opened the dialog no longer exists. Focus after a successful save from `+` was not measured. A possible fix is a `trackBy` on the table, which was left out because it is outside this fix and it needs a check that rows still show edited values.

## Deviations

* `class="example-container"` moved from the `<form>` to `<mat-dialog-content>`. The fields are no longer direct children of the form, so they lost `display: flex` and `width: 100%`. The CSS file did not need changing.
* `$id` and `$isEdit` are now the plain `id` and `isEdit` fields, and `setId` is called once in the constructor. The id no longer changes during the life of the component, so nothing needs to react to it.
* Tests added beyond the list in this spec: create without a photo, backdrop, Escape, reopening, payload, and removed routes.
* The `submit` test helper clicks `OK` instead of dispatching a `submit` event.
* The Material APIs behaved as assumed: `componentRef.injector` on `MatDialogRef`, and `injector`, `width` and `maxWidth` in the config.
