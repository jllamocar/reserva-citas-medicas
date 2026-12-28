# Proposal

## Why

Patients are exposed today only through `/v1/patients`. We want a second API version, `/v2/patients`, with full CRUD. It gives the API a versioned entry point that can change on its own later, without breaking `/v1` clients. It reuses the existing Patient service, repository, entity and DTO as the baseline.

## What Changes

- Add a new REST controller mapped to `/v2/patients` with these CRUD operations:
  - `GET /v2/patients`: list all patients
  - `GET /v2/patients/{id}`: get one patient
  - `POST /v2/patients`: create a patient, returns `201 Created` with a `Location` header
  - `PUT /v2/patients/{id}`: update a patient, returns the updated patient
  - `DELETE /v2/patients/{id}`: delete a patient, returns `204 No Content`
- Reuse the existing baseline: patient service, repository, entity, DTO (with its Bean Validation rules), the `defaultMapper` ModelMapper bean and the global exception handler. No new persistence or service code.
- At first, v2 keeps the same request/response contract as v1 (same JSON fields and validation).
- `/v1/patients` stays unchanged, including its HATEOAS endpoint. This is not a breaking change.
- Out of scope: the HATEOAS endpoint (`/hateoas/{id}`) for v2, pagination/search, and any schema change.

## Capabilities

### New Capabilities
- `patient-api`: HTTP CRUD contract for managing patients through the versioned `/v2/patients` API (list, get by id, create, update, delete, validation and error responses).

### Modified Capabilities
<!-- None: no existing specs under openspec/specs/ and /v1 behavior is unchanged. -->

## Impact

- **Code**: one new controller in `com.mitocode.controller`, plus a web-layer test under `src/test/java/com/mitocode/controller`. Existing classes are not modified.
- **APIs**: adds `/v2/patients` endpoints. `/v1/patients` is unaffected.
- **Dependencies**: none new. Uses `spring-boot-starter-webmvc`, `spring-boot-starter-validation`, ModelMapper, and `spring-boot-starter-webmvc-test` for tests.
- **Database**: none. Uses the same `patient` table through the existing JPA repository.
