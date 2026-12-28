# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

`mediapp-backend` is a Spring Boot 4.1.1 REST API (Java 25, Maven) for a medical appointments app, built as part of a MitoCode course. Code comments and user-facing messages are in Spanish.

## Commands

Use the Maven wrapper (`mvnw.cmd` on Windows PowerShell, `./mvnw` in Git Bash):

- Build: `./mvnw clean package`
- Run: `./mvnw spring-boot:run`
- All tests: `./mvnw test`
- Single test class: `./mvnw test -Dtest=MediappBackendApplicationTests`
- Single test method: `./mvnw test -Dtest=MediappBackendApplicationTests#contextLoads`

There is no linter/formatter configured.

## Database

PostgreSQL (Supabase) configured in `src/main/resources/application.yaml` via `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` env vars or a git-ignored `mediapp-backend/.env` (copy `.env.example`). There are no defaults: never write credentials in the YAML. `spring.jpa.hibernate.ddl-auto: update`, so schema is generated from the `@Entity` classes at startup — there are no migration scripts. The `@SpringBootTest` context test needs a reachable database.

## Architecture

Layered structure under `com.mitocode`, wired through interfaces with constructor injection (Lombok `@RequiredArgsConstructor` + `private final` fields):

- `controller` — `@RestController`s under `/v1/...` (e.g. `ExamContoller` → `/v1/exams`), depend on `IXxxService`.
- `service` — `IXxxService` interface + `XxxServiceImpl` (`@Service`), holds validation/business logic, depends on `IXxxRepo`.
- `repository` — `IXxxRepo` interface + `XxxRepoImpl` (`@Repository`). Currently `ExamRepoImpl` is a hand-written stub returning hardcoded data, not a Spring Data JPA repository.
- `model` — JPA entities using Lombok `@Data`, `@AllArgsConstructor`, `@NoArgsConstructor`, and `@EqualsAndHashCode(onlyExplicitlyIncluded = true)` with only the `@Id` field included. IDs are `Integer` named `id<Entity>` with `GenerationType.IDENTITY`. Foreign keys use `@JoinColumn(name = "id_<entity>", foreignKey = @ForeignKey(name = "fk_<table>_<ref>"))`.

Follow these naming conventions (`I` prefix for interfaces, `Impl` suffix for implementations) when adding new entities.

Lombok is wired explicitly as an annotation processor in the `maven-compiler-plugin` executions in `pom.xml`; keep that configuration if editing the build.

## Agents, Skills
SKILLS are located in ./agents/skills
AGENTS are located in ./agentes/subagents
FEATURES are located in ./agents/features