# Confirm Dialog Component 

|            |                          |
|------------|--------------------------|
|**Status**  |Implemented (design.md review open) |
|**Date**    |2026-28-10                |
|**Scope**   |`app/shared/components`   |
|**Affects** |`ConfirmDialogComponent`  |

> Specification for a reusable Angular Material confirmation dialog component.

---

# Part 1 - Specification

*Written before implementation.*

## Problem

Multiple features require asking the user for confirmation before executing destructive actions such as deleting records. Recreating the dialog in every feature leads to duplicated code and inconsistent behavior.

## Goal

Provide a reusable Angular Material dialog component that displays a confirmation message and returns the user's decision (`true` or `false`) to the caller.

## Scope

In scope:

* Reusable standalone Angular component.
* Located under `src/app/shared/components/confirm-dialog`.
* Uses Angular Material `MatDialog`.
* Returns `true` when the user confirms.
* Returns `false` when the user cancels.

Out of scope:

* Custom titles or messages.
* Icons or illustrations.
* Internationalization (i18n).
* Passing custom button labels.
* Styling beyond the default Angular Material appearance.

## Decisions

**The component ins implemented as a standalone component.**
No Angular module declaration is required, making it easier to import wherever it is needed.

**The template is defined inline instead of using a separate HTML file.**
The component is small enough that an inline template improves readability and keeps the implementation self-contained.

**The dialog returns boolean values.**
`true` indicates confirmation and `false` indicates cancellation, providing a simple and predictable contract.

**`MatDialogRef` is obtained using `inject()`.**
This follows the modern Angular dependency injection style and avoids constructor injection.

**The Delete button uses `cdkFocusInitial`.**
Keyboard focus is placed on the primary action when the dialog opens.

## Contract

The component exposes no inputs or outputs.

Behavior:

| User Action                 | Dialog Result |   
|-----------------------------|---------------|
| Click **Delete**            | `true`        |
| Click **Cancel**            | `false`       | 
| Close through `onNoClick()` | `false`       |

Consumers open the dialog through `MatDialog` and subscribe to the value returned by `afterClosed()`.

## Acceptance Criteria

* [x] The component exists under `src/app/shared/components/confirm-dialog`.
* [x] The component is standalone.
* [x] The selector is `app-confirm-dialog`.
* [x] The template uses Angular Material dialog directives.
* [x] Clicking **Cancel** closes the dialog with `false`.
* [x] The Delete button receives initial keyboard focus.
* [x] The component compiles without additional configuration.
* [] Review that component use design.md styles


## Expected Implementation

```text
src/
L app/
    L shared/
        L components/
            L confirm-dialog/
                L confirm-dialog.component.ts
```

The generated components should contain:

* Selector: `app-confirm-dialog`
* Standalone component
* Imports:

  * `MatDialogModule`
  * `MatButtonModule`
* Inline template
* `MatDialogRef` injected using `inject()`
* `onNoClick()` method that closes the dialog with `false`
* Delete button using `[mat-dialog-close]=true` and `cdkFocusInitial`

---

# Part 2 - Implementation Notes

*Written after implementation.*

## What Was Built

* `src/app/shared/components/confirm-dialog/confirm-dialog.component.ts`: `ConfirmDialogComponent`, selector `app-confirm-dialog`, importing `MatDialogModule` and `MatButtonModule`, with an inline template.
* Fixed copy: title "Confirm delete" (`mat-dialog-title`), message "Are you sure you want to delete this record?".
* **Cancel** calls `onNoClick()`, which closes with `false`. **Delete** uses `[mat-dialog-close]="true"` and `cdkFocusInitial`.
* Not wired into any consumer. No test file was added, because the expected implementation lists only the component file.

## Verification

* `npx ng build`: succeeds. It reports an initial bundle budget warning (837.85 kB against 500 kB). The component is not referenced by any route, so it is not in the bundle.
* `npx ngc -p tsconfig.app.json --noEmit` and `npx tsc --noEmit -p tsconfig.app.json`: succeed. `tsconfig.app.json` includes `src/**/*.ts`, and the file was confirmed in the compilation with `--listFilesOnly`.
* A temporary Vitest spec, since removed, confirmed the rendered directives, selector, `aria-labelledby` and the `true`/`false` results, and that Escape yields `undefined`. Its focus check failed only because jsdom has no layout, so the focus trap treats the button as not focusable.
* A temporary harness in headless Chrome, run outside the project, confirmed the following:
  * Delete has focus on open.
  * Cancel returns `false` and Delete returns `true`.
  * A backdrop click returns `undefined`.
  * axe-core reports 0 violations. `aria-hidden-focus` is incomplete on the CDK focus trap anchors, which Material renders.
* axe reported `color-contrast` as inapplicable in that run. Contrast was calculated by hand from computed colors in the light theme: about 6.2:1 for Cancel and 6.5:1 for Delete, with body text and title higher.
* `npx ng test --watch=false`: exits 1. Both tests in `src/app/app.spec.ts` fail with NG0201 (no `ActivatedRoute` provider). This is unrelated to this component.

## Open Items

* **design.md criterion is unverified.** No `design.md` exists in `mediapp-frontend`. The only file with that name in the workspace is `mediapp-backend/openspec/changes/add-patient-v2-endpoint/design.md`, which is a backend change design and not a style guide.
* **Escape and backdrop close are outside the contract.** Both make `afterClosed()` emit `undefined`, not `false`. Consumers must check for `true` rather than for `false`, or the contract must be extended.
* **Destructive action has initial focus.** Pressing Enter on open confirms the delete. This follows the decision above.
