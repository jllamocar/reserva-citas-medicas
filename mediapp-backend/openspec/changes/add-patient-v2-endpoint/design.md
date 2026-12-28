# Design

## Context

See proposal.md, section Why. The full Patient stack already exists and works for `/v1/patients`:

- `PatientController` (`/v1/patients`): CRUD plus `/hateoas/{id}`, using `IPatientService` and the `defaultMapper` `ModelMapper` bean.
- `IPatientService` / `PatientServiceImpl` extend the generic `ICRUD` / `CRUDImpl`. `save` clears the id by reflection to force an INSERT. `update` and `delete` call `findById` first, which throws `ModelNotFoundException` (mapped to 404).
- `IPatientRepo` extends `IGenericRepo` (`JpaRepository`).
- `PatientDTO` has the same field names as `Patient` and holds the Bean Validation rules.
- `ResponseExceptionHandler` (`@RestControllerAdvice`) maps `ModelNotFoundException` to 404, validation errors to 400 and `DataIntegrityViolationException` to 409. It applies to every controller.

The only test is `MediappBackendApplicationTests#contextLoads`, which needs a live database. `spring-boot-starter-webmvc-test` is already on the test classpath (`@WebMvcTest` is in `org.springframework.boot.webmvc.test.autoconfigure`).

## Goals / Non-Goals

**Goals:**
- Add `/v2/patients` CRUD by reusing the existing service, mapper, DTO and exception handling unchanged.
- Cover the v2 endpoints with DB-free web-layer tests.

**Non-Goals:**
- Changing the v1 controller or the shared service, repository, entity or DTO.
- A v2-specific DTO or a different contract. This can come later if v2 needs to change.
- HATEOAS, pagination, or Spring Framework's built-in API versioning.

## Decisions

1. **New class `PatientControllerV2` in `com.mitocode.controller`, `@RequestMapping("/v2/patients")`.**
   It follows the same structure as `PatientController`: `@RestController`, `@RequiredArgsConstructor`, `private final IPatientService service`, `private final ModelMapper defaultMapper`, plus the private helpers `convertToEntity`/`convertToDto`.
   - *Alternative:* a class also named `PatientController` in a `controller.v2` package. Rejected: both classes would get the default bean name `patientController`, which fails at startup unless a bean name is set explicitly. A distinct class name avoids this.
   - *Alternative:* add `/v2` methods to the existing controller. Rejected: it mixes versions in one class and makes it harder to change v2 later.

2. **Hard-coded path prefix instead of Spring Framework 7 API versioning (`version = "2"` + `ApiVersionConfigurer`).**
   The existing controllers hard-code `/v1/...` in `@RequestMapping`. Built-in versioning would need global configuration that also affects how v1 routes resolve. Keeping the literal prefix matches the codebase and limits this change to one class.

3. **Reuse `defaultMapper`.** `PatientDTO` and `Patient` have identical field names, so no custom `TypeMap` is needed. `MapperConfig` is not changed.

4. **Same HTTP semantics as v1.** POST returns `201` with a `Location` header from `ServletUriComponentsBuilder.fromCurrentRequest()`, so it automatically resolves to `/v2/patients/{id}`. PUT returns `200` with the body. DELETE returns `204`. Errors come from the global `ResponseExceptionHandler`. The spec's id-handling scenarios (POST ignores the client id, PUT uses the path id) are already guaranteed by `CRUDImpl`.

5. **Tests: `@WebMvcTest(PatientControllerV2.class)` + `@Import(MapperConfig.class)` + `@MockitoBean IPatientService`, using `MockMvc`.**
   This runs without a database and loads `ResponseExceptionHandler` (advice beans are part of the MVC slice). `MapperConfig` is a plain `@Configuration`, which the slice does not pick up, so it is imported explicitly. Not-found cases are simulated by making the mock throw `ModelNotFoundException`.
   - *Alternative:* `@SpringBootTest` against Supabase. Rejected: slow and needs a reachable database.

## Risks / Trade-offs

- [v1 and v2 controllers duplicate code] → This is intentional, so v2 can change on its own. The shared logic stays in the service layer.
- [The slice test may fail if `MessageConfig` or other MVC config needs beans not present in the slice] → If that happens, add only the missing config to `@Import`. Do not switch to a full context.
- [The "v1 unaffected" requirement is only checked by not touching v1 code] → Verify that no existing file changes, and optionally run a manual `GET /v1/patients` smoke test.
