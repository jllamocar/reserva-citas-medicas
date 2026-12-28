# Security — Authentication and Authorization with Supabase

| | |
| --- | --- |
| **Status** | Implemented — backend compiles (repackage blocked by a file lock), frontend builds; partially verified at runtime with curl (see Part 2) |
| **Date** | 2026-11-24 |
| **Scope** | `mediapp-backend` + `mediapp-frontend` |
| **Affects** | `com.mitocode.security.*`, `LoginController`, `MenuController`, `AdminUserController`, `CORS`, `application.yaml`, `login/*`, `interceptor/*`, `guard/*`, `layout`, `dashboard`, `not-403` |
| **Seed data** | `.agents/features/security/resources/data.sql` — **executed by the implementation as its first step** (see Seed Data) |
| **Detail** | [`backend.md`](backend.md) · [`frontend.md`](frontend.md) |

---

# Part 1 — Specification

## Problem

MediApp exposes REST endpoints for patients, medics, exams and consultations, and an Angular frontend that
consumes them. With no security, anyone holding the URL is in: there is no way to know who is calling, and no
way to decide which menu options each person may see.

Building a login from scratch means storing passwords, hashing them, issuing and signing tokens, and
maintaining the expiration cycle. That is a lot of infrastructure code that is not this application's
business.

## Goal

Delegate identity to **Supabase Auth** and let the backend only **validate** the token Supabase signs. The
application keeps **roles** and the **menu** in its own database, because that part *is* business.

Concretely:

1. The user signs in with email and password from the frontend.
2. The backend asks Supabase for the token and hands it to the browser as an **HttpOnly cookie** (the default
   mode) or as a **Bearer token** (the teaching mode).
3. Every following request carries that token; Spring Security validates it against Supabase.
4. The user's roles come from the local `user_data` / `user_role` tables.
5. The sidenav is built from what the role is allowed to see (`menu` / `menu_role`).

## Scope

In scope:

* Login, logout, and reading the authenticated user.
* JWT validation as an **OAuth2 Resource Server** against the Supabase issuer.
* Two token transports — HttpOnly cookie and Bearer header — switchable by configuration.
* Local roles merged with the token claims.
* Role-based menu served from the database.
* User creation: the Supabase user and the local row in a single operation.
* CORS with credentials, so the cookie travels between `localhost:4200` and `localhost:8080`.

## Decisions

**Supabase is the identity provider; the backend never stores passwords.**
`SupabaseServiceImpl` calls `/auth/v1/token?grant_type=password` over HTTP. If Supabase answers with an error
it is translated into `BadCredentialsException`. The local `user_data` table has no password column, and must
not have one.

**The backend is a Resource Server, not an Authorization Server.**
`spring.security.oauth2.resourceserver.jwt.issuer-uri` pointing at Supabase is enough: Spring downloads the
public keys and validates signature, issuer and expiration. There is no home-made class generating or parsing
JWTs.

**The identifier that joins both worlds is `supabase_user_id`, not the email.**
`User.supabaseUserId` holds the token's `sub`. Emails change; the `sub` does not. Every role and menu lookup
goes through `sub` (`findOneBySupabaseUserId`, `getMenusBySupabaseUserId`).

**Two authentication modes, one single switch.**
`app.auth.mode` on the backend (`cookie` | `bearer`) and `environment.AUTH_MODE` on the frontend. **Both have
to say the same thing.** If the backend reads the cookie while the frontend sends the header, no token
arrives and everything answers `401`. This is the easiest mistake to make in this feature.

* `cookie` (default, and the recommended one): the token lives in an `HttpOnly` cookie named `jwt`.
  JavaScript cannot read it, so an XSS does not walk away with the session.
* `bearer` (teaching mode): the token comes back in the response body, the frontend keeps it in
  `sessionStorage` and sends it in `Authorization`. Useful for Postman and for seeing the token; less secure.

On the Spring side the mode is decided by which `BearerTokenResolver` bean exists —
`CookieBearerTokenResolver` or `HeaderBearerTokenResolver`, each with its own `@ConditionalOnProperty`. The
rest of the configuration is identical in both modes.

**Application roles are local, not from the token.**
The Supabase JWT carries `role: authenticated` for everyone, which cannot tell an ADMIN from a USER. That is
why `WebSecurityConfig` adds, on top of the claim, the authorities read from `user_role`. The intended effect
is that changing permissions is an `UPDATE` in the database, not a token re-issue. If the user does not exist
locally, or is `enabled = false`, no local authority is granted: the token is valid but opens nothing.

**The menu is data, not code.**
`POST /v1/menus/user` returns the `menu` rows crossed with the user's roles. Adding an option is an `INSERT`
into `menu` + `menu_role`; the frontend does not change. That is why `data.sql` runs first: without those rows
the user signs in and sees an empty sidenav, which looks like a bug and is not one.

**Logout revokes at Supabase and always clears the cookie.**
`GET /auth/logout` invalidates the token at Supabase, but if that call fails the cookie is cleared anyway. The
worst outcome would be leaving the browser session alive because an external service did not answer.

**A `401` is returned as JSON, not as a login page.**
`RestAuthenticationEntryPoint` writes a `CustomErrorTemplate`, and `formLogin` is disabled. The frontend picks
it up in `serverErrorInterceptor`, shows the snackbar and navigates to `/login`. It is the application's only
automatic redirect.

**CSRF is disabled.**
This is a stateless API consumed by a SPA. In `bearer` mode there is no CSRF surface. In `cookie` mode the
protection comes from `SameSite=Lax` plus a single-origin CORS; for production this is revisited together with
`secure=true`.

**CORS declares a concrete origin, never `*`.**
`Access-Control-Allow-Credentials: true` is incompatible with the wildcard: the browser discards the response
and the cookie is never stored. `CORS.java` pins `http://localhost:4200`.

## Data Flow

One diagram per mode — same architecture, different token transport:

**Cookie mode (default)** — the token lives in an `HttpOnly` cookie the browser attaches by itself.

![Security — cookie mode](resources/security-diagram-cookie.svg)

**Bearer mode (teaching)** — the token comes back in the body and the frontend sends it in `Authorization`.

![Security — bearer mode](resources/security-diagram-bearer.svg)

```
  LOGIN (cookie mode)

  [login.component] --username/password--> LoginStore --> LoginService
        |                                                      |
        |                                   POST /login {username, password}
        v                                                      v
   /pages/dashboard <--- 200 true + Set-Cookie jwt ----- LoginController
                                                               |
                                                    SupabaseServiceImpl.login
                                                               |
                                POST supabase /auth/v1/token?grant_type=password
                                                               |
                                                    access_token (signed JWT)


  AUTHENTICATED REQUEST

  [any screen] --> credentialsInterceptor   (withCredentials: true)
               --> bearerTokenInterceptor   (only when AUTH_MODE = bearer)
               --> GET/POST /v1/...
                      |
               CookieBearerTokenResolver reads the jwt cookie
                      |
               Spring validates signature / issuer / expiration against Supabase (issuer-uri)
                      |
               JwtAuthenticationConverter
                      |-- claim "role"           -> authenticated
                      |-- user_data + user_role  -> ADMIN / USER / DBA
                      v
               Controller  (@PreAuthorize optional)


  MENU

  LayoutComponent --> POST /v1/menus/user --> MenuServiceImpl
                                                   |
                                    menu_role x user_role x menu   (by the token's sub)
                                                   v
                          [ Dashboard, Medics, Exams, ... ]  --> sidenav
```

## Contract

| Method | Path | Access | Input | Output |
| --- | --- | --- | --- | --- |
| `POST` | `/login` | public | `LoginRequest` | `200 true` + `Set-Cookie: jwt` (HttpOnly) · `401` |
| `POST` | `/login/bearer` | public | `LoginRequest` | `200 BearerLoginResponse` · `401` |
| `GET` | `/auth/logout` | public | — | `200` and an expired `jwt` cookie |
| `GET` | `/auth/user` | authenticated | — | `{"username": "email@domain"}` |
| `POST` | `/v1/menus/user` | public in config; uses the token when present | `{}` | `MenuDTO[]` |
| `POST` | `/v1/admin/users` | public in config (should be ADMIN) | `AdminUserRequest` | `AdminUserResponse` |

Contract notes:

* `/login` returns a `boolean`, not the token. In cookie mode the browser never sees the token.
* Invalid credentials return `401` **with no body**. The frontend does not show the exact reason, on purpose:
  an attacker is not told whether the email exists.
* `POST /v1/menus/user` is a `POST` with no body, by project convention. Without a token it returns an empty
  list (anonymous user), not an error.
* An **invalid or expired** token stops the request with `401` before the controller, even on `permitAll`
  routes.
* Every security error response uses the same `CustomErrorTemplate` shape — `timestamp`, `message`, `details`.

The per-piece detail lives in [`backend.md`](backend.md) and [`frontend.md`](frontend.md).

## Expected Files

**Backend** — `src/main/java/com/mitocode/`

| File | Role |
| --- | --- |
| `security/WebSecurityConfig.java` | Filter chain, public routes, JWT-to-authorities conversion |
| `security/ISupabaseService.java` · `SupabaseServiceImpl.java` | Login, user creation and logout against the Supabase API |
| `security/SupabaseSession.java` · `SupabaseUser.java` · `BearerLoginResponse.java` | Transport records |
| `security/CookieBearerTokenResolver.java` · `HeaderBearerTokenResolver.java` | Where the token is read from |
| `security/RestAuthenticationEntryPoint.java` | `401` response as JSON |
| `security/AuthorizeLogic.java` | Per-method role helper, for `@PreAuthorize` |
| `controller/LoginController.java` | `/login`, `/login/bearer`, `/auth/logout`, `/auth/user` |
| `controller/AdminUserController.java` + `service/impl/AdminUserServiceImpl.java` | User creation |
| `controller/MenuController.java` + `service/impl/MenuServiceImpl.java` | The user's menu |
| `model/User.java` · `Role.java` · `Menu.java` | `user_data`, `role`, `menu` entities and their join tables |
| `util/CORS.java` | CORS filter with credentials |
| `resources/application.yaml` | `issuer-uri`, `app.auth.*`, `app.supabase.*` |

**Frontend** — `src/app/`

| File | Role |
| --- | --- |
| `login/login.component.*` + `forms/login.form.ts` | Screen and form validation |
| `stores/login.store.ts` | Login state and navigation to the dashboard |
| `services/login.service.ts` | `/login`, `/login/bearer`, `/auth/logout`, `/auth/user` |
| `interceptor/credentials.interceptor.ts` | `withCredentials: true` on every request |
| `interceptor/bearer-token.interceptor.ts` | `Authorization` header, bearer mode only |
| `interceptor/server-error.interceptor.ts` | `401` → snackbar and redirect to `/login` |
| `guard/cert.guard.ts` | Menu-based route guard (written, currently inactive) |
| `services/menu.service.ts` + `pages/layout/layout.component.*` | Dynamic menu and logout |
| `environments/environment*.ts` | `HOST`, `RETRY`, `AUTH_MODE` |

## Acceptance Criteria

Legend: `[x]` = actually verified in the 2026-11-24 implementation session. `[ ]` = implemented but **not**
verified — it needs a real Supabase login (a known password), the frontend and a browser. See Part 2 → Verification.

* [x] `data.sql` was executed as the first implementation step and the row counts in Seed Data match.
      (Every statement inserted cleanly on 2026-11-24. See Part 2 → Seed data.)
* [ ] `POST /v1/admin/users` creates the user in Supabase **and** the `user_data` row with its
      `supabase_user_id`. (Only the validation `400` and the unknown-role rejection before Supabase were exercised.)
* [ ] Successful login in cookie mode: `200 true`, a `jwt` cookie flagged `HttpOnly`, and the browser lands on
      `/pages/dashboard`.
* [ ] The `jwt` cookie is **not** visible from `document.cookie` in the browser console.
* [ ] Login with a wrong password returns `401` and the login screen stays put.
      (Backend half verified with curl against the real Supabase: `401`, empty body. The screen was not exercised.)
* [ ] The sidenav shows only the options for the role: an ADMIN sees more entries than a USER.
* [ ] `GET /auth/user` returns the signed-in user's email and the dashboard displays it.
* [ ] `GET /auth/logout` clears the cookie; a later call to a protected endpoint returns `401` and the frontend
      redirects to `/login`. (Only the expired `Set-Cookie` without a token was seen with curl.)
* [x] A protected endpoint called with no token answers `401` with the `CustomErrorTemplate` JSON, not HTML.
      (Verified with curl against the running backend; the frontend redirect was not exercised.)
* [ ] Switching `app.auth.mode` and `environment.AUTH_MODE` to `bearer`, login returns `access_token`, the
      `Authorization` header travels on every request, and everything above still works.
* [ ] With the two modes misaligned (one `cookie`, the other `bearer`), protected calls return `401`: that is
      the expected symptom, not a bug. (Only the backend side seen: in cookie mode an `Authorization` header is
      ignored and the call answers `401`.)
* [ ] From `http://localhost:4200` no CORS errors appear and the cookie is stored. (The preflight headers were
      checked with curl; no browser was used.)
* [ ] Disabling a user (`enabled = false`) removes every local authority without touching Supabase.

## Prerequisites

**1. A Supabase project.** With `app.supabase.url`, `anon-key` and `service-role-key` configured, and
`issuer-uri` pointing at that same project. The `service-role-key` is used only to create users and **never**
leaves the server.

**2. The database.** PostgreSQL reachable. `spring.jpa.hibernate.ddl-auto: update` creates `user_data`, `role`,
`menu`, `user_role` and `menu_role` on first boot.

**3. The administrator already exists.** `user_data` already holds user `1` with its real
`supabase_user_id`. The `user_role (1,1)` and `(1,3)` rows in `data.sql` point at it, so nothing has to be
created through the API before running the seed.

**4. The frontend on `http://localhost:4200`.** It is the only origin `CORS.java` accepts.

## Seed Data — first implementation step

The implementation **executes `resources/data.sql` itself**, before writing any code. It runs against the
database configured in `spring.datasource` (`url`, `username`, `password` from `application.yaml` or their
environment variables), in file order:

1. The three `role` rows: ADMIN, USER, DBA.
2. The `user_data` row for user 2. Its `supabase_user_id` must match a real Supabase user; otherwise that user
   can log in but will have no roles and no menu.
3. The `user_role` rows for users 1 and 2.
4. The `menu` and `menu_role` rows.

Each statement runs on its own. A duplicate-key error means the row is already there and is **not** a failure:
continue with the next statement. Any other error (missing table, foreign key) stops the implementation and
is reported.

After running it, verify the counts:

| Table | Expected rows |
| --- | --- |
| `role` | 3 (ids 1–3) |
| `menu` | 9 (ids 1–9) |
| `menu_role` | 14 (9 for ADMIN, 5 for USER) |
| `user_role` | 3 — `(1,1)`, `(1,3)`, `(2,2)` |

Record the result in Part 2 → Verification.

---

# Part 2 — Implementation

Implementation session: 2026-11-24, by the `writer-full-stack-code` subagent. Nothing was committed to git.

An earlier Part 2 (dated 2026-11-23) described an implementation that was **not in the code**: there was no
`security/` package, no login/menu/admin controllers, no frontend guard and only one interceptor. This Part 2
replaces it and describes only what exists and was checked today.

## Seed data

`data.sql` was the first step. `psql` is not installed on this machine, so a throwaway JDBC runner (Java 25 +
the PostgreSQL driver from `~/.m2`) ran the file against the configured `spring.datasource`, one statement at a
time, in file order. A duplicate-key error would have counted as "already there"; any other error would have
stopped the run. Because `user_role` has no primary key, each `user_role` insert was preceded by an existence
check so that a re-run would not duplicate rows. `data.sql` was not edited and no existing row was changed.

State before the run: the five tables already existed (Hibernate had created them). `user_data` held only user
`1`. `role`, `user_role`, `menu` and `menu_role` were empty.

All 30 statements returned **INSERTED**: no duplicates and no errors.

| Table | Expected | Actual |
| --- | --- | --- |
| `role` | 3 (ids 1–3) | 3: ADMIN, USER, DBA |
| `menu` | 9 (ids 1–9) | 9 |
| `menu_role` | 14 (9 ADMIN, 5 USER) | 14: 9 ADMIN, 5 USER |
| `user_role` | 3 — `(1,1)`, `(1,3)`, `(2,2)` | 3: `(1,1)`, `(1,3)`, `(2,2)` |
| `user_data` | — | 2 (user 1 already present, user 2 inserted) |

Note: `data.sql` inserts explicit ids into `IDENTITY` columns, so the sequences do not advance. A later insert
that relies on the sequence could collide with ids 1–3 (`role`), 1–9 (`menu`) or 1–2 (`user_data`). This is why
`AdminUserServiceImpl` computes `MAX(id_user) + 1` itself (see Deviations).

## What was built

**Backend** (`mediapp-backend/src/main/java/com/mitocode/`)

- `security/` (new package): `WebSecurityConfig`, `ISupabaseService`, `SupabaseServiceImpl`, `SupabaseSession`,
  `SupabaseUser`, `BearerLoginResponse`, `CookieBearerTokenResolver`, `HeaderBearerTokenResolver`,
  `RestAuthenticationEntryPoint`, `AuthorizeLogic`.
- `controller/`: `LoginController`, `MenuController`, `AdminUserController` (new).
- `service/`: `IMenuService`, `IAdminUserService`; `service/impl/`: `MenuServiceImpl`, `AdminUserServiceImpl` (new).
- `repository/`: `IUserRepo`, `IRoleRepo`, `IMenuRepo` (new). The menu queries are native SQL with `distinct`,
  filtered by `enabled = true`.
- `dto/`: `MenuDTO`, `LoginRequest`, `AdminUserRequest`, `AdminUserResponse` (new).
- `util/CORS.java`: rewritten as a `HIGHEST_PRECEDENCE` servlet `Filter` with credentials and `Expose-Headers:
  Set-Cookie`. It answers `OPTIONS` with `200`. The previous `WebMvcConfigurer` version is kept commented out.
- `resources/application.yaml`: added `spring.security.oauth2.resourceserver.jwt.issuer-uri`
  (`${SUPABASE_URL:…}/auth/v1`), `app.auth.mode` (`${AUTH_MODE:cookie}`), `app.auth.cookie.*`, `app.supabase.*`
  and `app.front.url`. `app.supabase.service-role-key` points at the existing `supabase.key` property, so the secret
  is not duplicated.
- Already present and **not changed**: `model/User`, `Role`, `Menu`, and the
  `spring-boot-starter-security-oauth2-resource-server` dependency in `pom.xml`.

**Frontend** (`mediapp-frontend/src/`)

- `environments/environment.ts`, `environment.development.ts`: `AUTH_MODE: 'cookie' as AuthMode`.
- `app/model/auth-mode.ts` (`AuthMode`, `TOKEN_NAME`), `model/login.ts`, `model/menu.ts` (new).
- `app/services/login.service.ts`, `services/menu.service.ts` (new).
- `app/interceptor/credentials.interceptor.ts`, `bearer-token.interceptor.ts` (new).
  `server-error.interceptor.ts`: the `401` branch now calls `router.navigate(['/login'])`. It was a commented TODO.
- `app/app.config.ts`: interceptors registered as `[credentialsInterceptor, bearerTokenInterceptor, serverErrorInterceptor]`.
- `app/pages/forms/login.form.ts`, `app/store/login.store.ts` (new). `app/login/login.component.*` was a
  "login works!" stub and is now a Material card with a Signal Forms form. `$loggingIn` is cleared in `finalize`.
- `app/guard/cert.guard.ts` (new): returns `true`, with the menu-based version commented out.
- `app/store/dashboard.store.ts`, `app/pages/dashboard/dashboard.component.ts`,
  `app/pages/not-403/not-403.component.ts` (new, minimal).
- `app/pages/pages.routes.ts`: added `dashboard` and `not-403`, and `canActivate: [certGuard]` on every route except `not-403`.
- `app/pages/layout/layout.component.*`: the sidenav is a `@for` over `$menus()` (`toSignal(menuService.getMenusByUser())`)
  inside a `<nav>`. The Logout item calls `logout()` and navigates to `/login` without waiting.
  **Static entries:** all nine static buttons are kept in an HTML comment, including Medicamentos. See Deviations.

## Verification

**Compiled / built**

- Backend: the first `./mvnw clean package -DskipTests` (JDK `~/.jdks/corretto-25.0.4.1`) ended in **BUILD SUCCESS**.
  After a one-line change to `RestAuthenticationEntryPoint` (UTF-8 charset), `clean` could not delete
  `target/mediapp-backend-0.0.1-SNAPSHOT.jar`. A stray `java -jar` process from this session's first run attempt
  holds the file lock. That attempt failed because port 8080 was in use, but the JVM stayed alive. Stopping it was
  not permitted in this session. `./mvnw package -DskipTests` without `clean` **compiled all 104 main and 6 test
  sources with no errors**, then failed at `spring-boot:repackage` on the same lock. The final code is compiled;
  the final jar was not repackaged.
- Backend tests: not run (`-DskipTests`). The `@WebMvcTest` controller tests now load Spring Security and
  probably need security test setup; this was not checked.
- Frontend `npm run build`: **success**. The only output was bundle-budget warnings (initial bundle above 500 kB, and
  `consult-design.component.css` above 4 kB).

**Exercised at runtime.** The backend ran locally on port **8099**, because port 8080 is held by another,
pre-existing process. It was started first from the jar and then via `spring-boot:run` from the final classes,
and called with curl. No frontend and no browser were used.

| Check | Result |
| --- | --- |
| `GET /v1/exams`, `GET /v1/patients` with no token | `401`, `application/json;charset=UTF-8`, `CustomErrorTemplate` body |
| `GET /v1/exams` with an invalid `jwt` cookie | `401` JSON |
| `GET /v1/exams` with only an `Authorization` header (cookie mode) | `401` JSON (the header is ignored in cookie mode) |
| `GET /auth/user` with no token | `401` JSON |
| `POST /v1/menus/user` with no token | `200 []` |
| `OPTIONS /login` | `200`, `Allow-Origin: http://localhost:4200`, `Allow-Credentials: true`, `Expose-Headers: Set-Cookie` |
| `POST /login` and `/login/bearer` with a wrong password for `usuario@example.com` | `401`, empty body. Calling Supabase directly with the same anon key returned `invalid_credentials`, which confirms the key is accepted and the rejection is the password |
| `GET /auth/logout` with no token | `200` + `Set-Cookie: jwt=; Max-Age=0; …; HttpOnly; SameSite=Lax` |
| `POST /v1/admin/users` with an invalid body | `400` with the validation messages |
| `POST /v1/admin/users` with an unknown role | Rejected before calling Supabase, but as `500` (see Deviations) |
| Supabase `/auth/v1/.well-known/openid-configuration` | `200`, so `issuer-uri` discovery is reachable |

**Not verified:** every flow that needs a successful Supabase login, which needs a known password. That covers the
cookie being set, `/auth/user` with a token, local roles in the authorities, role-based menus, the dashboard,
bearer mode, the misaligned-modes case, the disabled user, user creation through the API, and everything in the browser.

## Deviations and notes

- **Public routes.** `backend.md` lists only `/login`, `/login/bearer` and `/auth/logout`. The Contract table says
  `/v1/menus/user` and `/v1/admin/users` are "public in config", so both are in `permitAll`, along with `/error`.
  **`/v1/admin/users` is open to anyone.** Restrict it to ADMIN before any non-local use.
- **Error body field name.** The spec shows `timestamp`. The existing `CustomErrorTemplate` record names it
  `dateTime`; it was reused unchanged.
- **File locations.** The spec names `forms/login.form.ts` and `stores/login.store.ts`. The project uses
  `pages/forms/` and `store/`, and those were followed. The backend package is `repository/`, not `repo/`.
- **User creation inserts with native SQL.** `User.idUser` is `IDENTITY`, and `data.sql` inserted explicit ids,
  so the sequence is behind. `AdminUserServiceImpl` therefore uses the forced `idUser` or `MAX(id_user) + 1`, and
  writes `user_data` and `user_role` with native `INSERT`s in `IUserRepo`. A JPA `save()` with an assigned id on a
  generated-id entity would be treated as a merge of a non-existent row.
- **Errors return 500.** An unknown role, a duplicate username or a Supabase failure throws
  `IllegalArgumentException`. `ResponseExceptionHandler` has no handler for it, so these come back as `500`. A
  future `AccessDeniedException` from `@PreAuthorize` would also become `500`. The shared handler was left unchanged.
- **Static sidenav entries.** `frontend.md` says a static Medicamentos entry stays below the `@for` "because that
  option does not exist in the `menu` table". It does exist: `data.sql` menu 9, `RAG → /pages/drug-rag`, ADMIN only.
  Keeping the static entry would show it twice to an ADMIN, so it was commented out with the other static entries.
  As a consequence, a USER no longer sees a drug-rag link. `/pages/consult-wizard-design` ("Register Consult D.") is
  not in the `menu` table, so it is no longer in the sidenav. It is still reachable by URL, because the guard is inactive.
- **Session policy.** `sessionManagement(STATELESS)` and `httpBasic` disabled were added. The spec does not mention
  them; they follow the stateless-API decision.
- **Existing endpoints now need a token.** Every other route needs authentication, including `/v1/**`, RAG,
  chat, the agent and MCP.
- **Default route.** `''` still redirects to `pages/patient`. Without a session the first call returns `401`, and
  the interceptor sends the user to `/login`.
- **Configuration.** The anon key was added to `application.yaml` by the user during this session, as the default
  of `${SUPABASE_ANON_KEY:…}`. The service-role key reuses `supabase.key` (`SUPABASE_SERVICE_ROLE_KEY`).

