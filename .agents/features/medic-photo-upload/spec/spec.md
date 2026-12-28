# Medic Photo Upload

| | |
| --- | --- |
| **Status** | Implemented; compiled, built and covered by automated tests. Not verified against a real Supabase bucket or in a browser |
| **Date** | 2026-11-04 |
| **Scope** | `mediapp-backend` + `mediapp-frontend` |
| **Affects** | `MedicContoller`, `MedicServiceImpl`, `IMedicService`, `ResponseExceptionHandler`, `InvalidPhotoException` (new), `PhotoUploadException` (new), `application.yaml`, `MedicControllerTest`, `MedicPhotoUploadTest` (new); frontend `medic.service.ts`, `medic.form.ts`, medic list and edit pages, `medic.component.spec.ts` (new) |

---

# Part 1 — Specification

## Problem

The medic photo is stored as a URL in `Medic.photoUrl`, users need to upload an image file from the medic screen dialog.

## Goal

Send the photo together with the medic data in a single request. The backend receives the file, uploads it to a public Supabase Storage bucket, and persists the resulting public URL.

## Scope

In scope:

* Upload during medic create and update.
* Storage in a public Supabase bucket named `photos`.
* Server-side validation of file type images and size 2MB.

## Decisions

**The file travels through the backend, not straight to Supabase from the browser.**
The service role key stays server-side, and no bucket CORS or RLS policy is needed. 

**The upload is part of `POST /v1/medics` and `PUT /v1/medics/{id}`, not a dedicated endpoint.**
One request per user action, no half-saved states.

**The Supabase call lives inside `MedicServiceImpl`, with no storage abstraction.**
Explicitly chosen for simplicity.

**The object name is `medics/{uuid}.{ext}` and does not include `idMedic`.**
Lets the upload happen before the entity is persisted, so create stays a single insert instead of insert-then-update.

**Replaced photos are left in the bucket.**
Explicitly chosen for simplicity.

**The bucket name `photos` is not hardcoded.**
Configuration property must be in application.yml or properties.

## Contract

Both endpoints consume `multipart/form-data` with two parts:

| Part | Type | Required | Description |
| --- | --- | --- | --- |
| `medic` | `application/json` | yes | `MedicDTO` payload, validated |
| `file` | `image/*` | no | Photo to upload |

```
POST /v1/medics        -> 201 Created + Location header
PUT  /v1/medics/{id}   -> 200 OK + MedicDTO
```

The `medic` part must carry the `application/json` content type. A plain string part is rejected with `415 Unsupported Media Type`.

When `file` is absent, `photoUrl` is left untouched: the existing URL travels in `MedicDTO.photo` and is mapped back onto the entity.

## Acceptance Criteria

* [] Creating a medic with a file stores the object in the bucket and persists its public URL.
* [] Creating a medic without a file succeeds and leaves `photoUrl` empty.
* [] Updating a medic without a file preserves the existing photo.
* [] Updating a medic with a file replaces the stored URL.
* [] A non-image file is rejected.
* [] A file above the configured limit is rejected.
* [] `GET /v1/medics` returns the photo URL so the list can render it.
* [x] The project compiles.

---

# Part 2 — Implementation Record

Only "The project compiles" is ticked above. The other criteria were exercised by automated tests against stand-ins (see the table), not against the real bucket, a real table or a browser, so they stay unticked until someone runs them for real.

## What was verified

**Compiled or built**

| Check | Result |
| --- | --- |
| `./mvnw clean package -DskipTests` (JDK 25) | BUILD SUCCESS |
| `npm run build` | Success. Prints the bundle budget warning (904.16 kB against 500 kB) |

**Exercised by automated tests**

| Check | Result |
| --- | --- |
| `./mvnw test` | 156 run, 0 failures. Includes `MediappBackendApplicationTests`, which started the full context against the configured database |
| `ng test --watch=false` | 19 run: 17 passed, 2 failed. Both failures are in `app.spec.ts` (`No provider found for ActivatedRoute`) and were already there before this feature |

`MedicPhotoUploadTest` (20 tests) runs the real controller, service, mapper and handler on a real embedded Tomcat, sends real multipart HTTP requests, and uses a local HTTP server in place of Supabase. The repositories are mocks.

`medic.component.spec.ts` (7 tests) renders the real components in jsdom and inspects the `FormData` sent through `HttpTestingController`. No backend is involved.

| Criterion | Exercised by | Not exercised |
| --- | --- | --- |
| Create with file stores object and persists URL | Local Supabase stand-in checks path, auth headers, content type and bytes; mock repository receives the public URL | Real bucket, real insert |
| Create without file leaves `photoUrl` empty | Mock repository | Real insert |
| Update without file preserves photo | Backend with mock repository; frontend sends the existing URL in `medic` | Real update |
| Update with file replaces URL | Backend with mock repository; frontend sends the file | Real bucket, real update |
| Non-image rejected | 415 from real Tomcat; frontend blocks it before sending | Browser |
| File above limit rejected | 413 from real Tomcat at 2MB + 1 byte, 5MB and 15MB; exactly 2MB accepted; frontend blocks it before sending | Browser |
| `GET /v1/medics` returns photo URL | MockMvc; the list renders the `<img>` in jsdom | Real table, image loading in a browser |

**Exercised at runtime outside the tests**

Only one unauthenticated request to the project's public storage URL for a missing object. It answered `Object not found` rather than `Bucket not found`, which shows the derived URL is right and a `photos` bucket exists. No object was uploaded and the service role key was never used.

**Not verified**

* An upload to the real bucket with the real service role key.
* A photo URL written to or read from the real `medic` table.
* The screen in a browser: file picker, list images, snackbar, CORS preflight on the multipart `PUT`.

## Setup required

* Set `SUPABASE_SERVICE_ROLE_KEY` in the backend environment. It has no real default, so until it is set every upload fails with 502. Requests without a file keep working.
* Confirm the `photos` bucket is public.

Optional variables: `SUPABASE_URL` (the default is derived from the project ref in the existing database username), `SUPABASE_BUCKET` (default `photos`), `MEDIC_PHOTO_MAX_SIZE` (default `2MB`), `MEDIC_REQUEST_MAX_SIZE` (default `3MB`; keep it above the photo limit, because the request also carries the JSON part). The frontend limit is a separate constant in `medic.form.ts`, so changing the backend limit does not change the client-side message.

No `ALTER TABLE` is needed: `photoUrl` is already nullable with length 250, and `MedicDTO.photo` is already optional.

## Deviations and decisions beyond Part 1

* **Allowed types are narrower than `image/*`.** Only JPEG, PNG, GIF and WEBP are accepted, because the object extension comes from a whitelist. SVG is rejected on purpose: the bucket is public and an SVG can carry scripts.
* **Type validation trusts the part's declared `Content-Type`.** The file's bytes are not inspected, so a client that lies about the type gets through. The object is still stored under a whitelisted image type and the original filename is never used.
* **Error statuses, which Part 1 left open.** Disallowed type: 415. Oversized file: 413. Truncated multipart: 400. Supabase failure: 502, with nothing saved and no upstream detail exposed. All of these use `CustomErrorTemplate`.
* **`medic` part with the wrong type, or a plain JSON request:** 415 as specified, but the body is Spring's default `ProblemDetail`, not `CustomErrorTemplate`. The same applies to the 400 for a missing `medic` part.
* **`server.tomcat.max-swallow-size: 20MB` was added.** With Tomcat's 2MB default, a 15MB upload got an aborted connection instead of the 413 (confirmed by running the test with that default). Above 20MB the client may still see an aborted connection.
* **Order of operations.** The file, specialty and medic id are all checked before uploading, so a rejected request leaves nothing in the bucket. If the database write fails after the upload, the object stays in the bucket, as with replaced photos.
* **`PUT` follows the contract literally.** A client that sends no file and no `photo` clears `photoUrl`. The frontend always sends the existing URL.
* **The photo URL text input was removed** from the medic form, so a URL can no longer be typed by hand. The existing photo is shown as a preview and kept on edit.
* **Additions to the frontend:** a photo column in the list, and a snackbar with the backend message when saving fails. Previously a failed save showed nothing.
* **`MedicService.save` and `update` inherited from `GenericService` now get a 415 from the backend.** `GenericService` was left unchanged and nothing calls them; use `saveWithPhoto` and `updateWithPhoto`.
* **`MedicControllerTest` was migrated** from JSON bodies to the `medic` part. Its assertions are unchanged.
