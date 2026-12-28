# Tasks

## 1. v2 controller

- [ ] 1.1 Create `src/main/java/com/mitocode/controller/PatientControllerV2.java` (`@RestController`, `@RequestMapping("/v2/patients")`, `@RequiredArgsConstructor`, injecting `IPatientService service` and `ModelMapper defaultMapper`). Verify `./mvnw clean compile` succeeds.
- [ ] 1.2 Implement `findAll` (`GET`) and `findById` (`GET /{id}`) returning `ResponseEntity<List<PatientDTO>>` / `ResponseEntity<PatientDTO>`, with private `convertToEntity`/`convertToDto` helpers (Spanish comments, as in v1). Verify it compiles.
- [ ] 1.3 Implement `save` (`POST`, `@Valid @RequestBody`, returns `201` with `Location` built by `ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")`), `update` (`PUT /{id}`, returns `200` with body) and `delete` (`DELETE /{id}`, returns `204`). Verify it compiles and `PatientController` (v1) is unchanged.

## 2. Web-layer tests

- [ ] 2.1 Create `src/test/java/com/mitocode/controller/PatientControllerV2Test.java` with `@WebMvcTest(PatientControllerV2.class)`, `@Import(MapperConfig.class)`, `@MockitoBean IPatientService` and `MockMvc`. Verify the empty test class starts the slice context with `./mvnw test -Dtest=PatientControllerV2Test`.
- [ ] 2.2 Add tests for list (200 with items, 200 with `[]`) and get by id (200, and 404 when the mock throws `ModelNotFoundException`). Verify they pass with `./mvnw test -Dtest=PatientControllerV2Test`.
- [ ] 2.3 Add tests for create (201 with `Location` ending in `/v2/patients/{id}`, empty body) and the validation failures (missing `firstName`, 7-character `dni`, invalid `email` → 400 with the field name in the message, and the service is never called). Verify they pass.
- [ ] 2.4 Add tests for update (200 with body containing the path id, 404 for unknown id) and delete (204, 404 for unknown id, 409 `DATA INTEGRITY VIOLATION` when the mock throws `DataIntegrityViolationException`). Verify they pass.

## 3. Integration check

- [ ] 3.1 Run `./mvnw test -Dtest=PatientControllerV2Test` and confirm all tests pass. Then, with the database reachable, run the app (`./mvnw spring-boot:run`) and smoke-test `GET /v2/patients`, `POST /v2/patients` with a record from `testdata/patient.json`, and `GET /v1/patients`, confirming v1 still responds as before.
