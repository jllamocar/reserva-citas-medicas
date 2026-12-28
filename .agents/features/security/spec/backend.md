# Security — Backend

Companion to [`spec.md`](spec.md). This file holds the detail of each backend piece: what it does, where it
lives, and what must not be broken. The reasoning behind the choices is in the main spec.

---

## Data Model

Five tables. Hibernate creates them with `ddl-auto: update`; the initial content comes from
[`resources/data.sql`](resources/data.sql).

| Table | Entity | Content |
| --- | --- | --- |
| `user_data` | `User` | `id_user`, `username` (email), `supabase_user_id`, `enabled` |
| `role` | `Role` | ADMIN, USER, DBA |
| `user_role` | join table | which roles each user has |
| `menu` | `Menu` | `name`, `icon`, `url` of each sidenav option |
| `menu_role` | join table | which roles see each option |

Three details that matter:

* `User` maps to **`user_data`**, not to `user`. `user` is a reserved word in PostgreSQL.
* `User.roles` and `Menu.roles` are `FetchType.EAGER`. They are read outside a transaction — during JWT
  conversion and while building the menu; as `LAZY` they would blow up with `LazyInitializationException`.
* `User` has no password column. Passwords live only in Supabase.

---

## `security/` — the pieces

### `WebSecurityConfig`

Annotated with `@EnableWebSecurity` and `@EnableMethodSecurity` (the latter enables `@PreAuthorize`).

The `SecurityFilterChain` does four things:

1. Disables `csrf` and `formLogin`. This is an API for a SPA.
2. Declares the public routes: `/login`, `/login/bearer`, `/auth/logout`. `anyRequest().authenticated()` closes the rest.
3. Registers `RestAuthenticationEntryPoint` as the response to unauthenticated access.
4. Configures `oauth2ResourceServer` with the injected `BearerTokenResolver` and a custom
   `JwtAuthenticationConverter`.

```java
.oauth2ResourceServer(oauth2 -> oauth2
        .bearerTokenResolver(bearerTokenResolver)   // cookie or header, per app.auth.mode
        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
)
```

**The converter is the heart of authorization.** It builds the authority list from three sources:

| Source | Method | Contributes |
| --- | --- | --- |
| `scope` / `scp` claim | `JwtGrantedAuthoritiesConverter` | `SCOPE_*`, usually empty with Supabase |
| `role` claim | `getRoleAuthorities` | `authenticated` — the same for everyone |
| `user_role` in the database | `getLocalRoleAuthorities` | `ADMIN`, `USER`, `DBA` |

`getLocalRoleAuthorities` looks the user up by `jwt.getSubject()` and returns an empty list if the user does
not exist or is `enabled = false`. That is the switch for locking someone out without touching Supabase.

`converter.setPrincipalClaimName("email")` also makes `authentication.getName()` the email instead of the
UUID. That is where the `GET /auth/user` response comes from.

> Note: local authorities are read **on every request**, so there is one `user_data` query per call. It is
> simple and always fresh; if it ever becomes a cost, that is where a cache goes.

### `CookieBearerTokenResolver` and `HeaderBearerTokenResolver`

Both implement `BearerTokenResolver` and both carry `@ConditionalOnProperty` on `app.auth.mode`, so **only one
of them exists in the context**:

```java
@ConditionalOnProperty(name = "app.auth.mode", havingValue = "cookie", matchIfMissing = true)
public class CookieBearerTokenResolver implements BearerTokenResolver { ... }

@ConditionalOnProperty(name = "app.auth.mode", havingValue = "bearer")
public class HeaderBearerTokenResolver implements BearerTokenResolver { ... }
```

The cookie one walks `request.getCookies()` looking for `jwt`. The header one delegates to Spring's
`DefaultBearerTokenResolver`. `matchIfMissing = true` on the cookie resolver means that with the property
absent, the default mode is cookie.

If both beans are ever missing the application does not start: `WebSecurityConfig` requires one through its
constructor.

### `SupabaseServiceImpl`

Three HTTP calls through `RestClient`, each with its own key:

| Method | Supabase endpoint | Key | Failure |
| --- | --- | --- | --- |
| `login` | `POST /auth/v1/token?grant_type=password` | `anon-key` | `BadCredentialsException` |
| `createAuthUser` | `POST /auth/v1/admin/users` | `service-role-key` | `IllegalArgumentException` |
| `logout` | `POST /auth/v1/logout` | the user's token | `IllegalStateException` |

`createAuthUser` sends `email_confirm: true` so the user is active without going through the confirmation
email, and stores `username` in `user_metadata`.

**The `service-role-key` bypasses every Supabase security rule.** It is used only here, only to create users,
and is never sent to the browser.

### `RestAuthenticationEntryPoint`

Answers `401` with `Content-Type: application/json` and a `CustomErrorTemplate` body:

```json
{ "timestamp": "...", "message": "Token not found or invalid", "details": "/v1/patients" }
```

If some filter left a `msg` attribute on the request, that text is used instead. Without this class Spring
would return an HTML error page the frontend cannot interpret.

### `AuthorizeLogic`

A helper component for per-method authorization:

```java
@PreAuthorize("@authorizeLogic.hasAccess('findAll')")
```

It compares the user's authorities against the set allowed for that logical name, resolved in a `switch`.
**Nothing uses it today**; it stands as an example of the alternative to `hasAuthority(...)` once the rule gets
complicated.

### Transport records

* `SupabaseSession` — the raw Supabase response: `access_token`, `refresh_token`, `expires_in`, `expires_at`,
  `token_type`, `user`.
* `BearerLoginResponse` — what the client gets back in bearer mode, with `BearerLoginResponse.from(...)` as the
  only constructor in use. It leaves out the `user` map, which the frontend has no use for.
* `SupabaseUser` — `id` and `email`, with `@JsonIgnoreProperties(ignoreUnknown = true)` because Supabase
  returns many more fields and that response changes between versions.

---

## Controllers

### `LoginController`

No class-level `@RequestMapping`: the paths are absolute.

**`POST /login`** — cookie mode. Asks Supabase for the session and builds the cookie:

```java
ResponseCookie cookie = ResponseCookie.from("jwt", session.accessToken())
        .httpOnly(true)                              // JavaScript cannot read it
        .secure(secureCookie)                        // app.auth.cookie.secure
        .path("/")
        .sameSite(sameSite)                          // app.auth.cookie.same-site
        .maxAge(Duration.ofSeconds(session.expiresIn()))
        .build();
```

It returns `true`. Any exception turns into a `401` with no body.

**`POST /login/bearer`** — the same login, returning `BearerLoginResponse`. A teaching endpoint: this is the
one used from Postman.

**`GET /auth/logout`** — resolves the token through the same `BearerTokenResolver` (so it works in both
modes), calls Supabase, and **always** sends the cookie back with `maxAge(0)`. The empty `catch` is
deliberate: local logout cannot depend on Supabase answering.

**`GET /auth/user`** — returns `{"username": ...}` read from `SecurityContextHolder`. It is not in the public
route list, so it requires a token. This is what the dashboard consumes.

### `AdminUserController` + `AdminUserServiceImpl`

`POST /v1/admin/users` with `AdminUserRequest`: `idUser` (optional), `email`, `username`, `password`, `roles`.

The service, inside a `@Transactional`:

1. Uses the email as `username` when none is given.
2. Rejects the request if the `username` already exists.
3. Checks that **every** requested role exists (`findByNameIn`); if one is missing it fails before creating
   anything in Supabase.
4. Creates the user in Supabase.
5. Saves the local row with the returned `supabaseUserId`, `enabled = true` and its roles.

`idUser` can be forced — that is how the user 1 referenced by `data.sql` gets created. When absent,
`getNextId()` computes `MAX(id_user) + 1`.

> Known weak point: if step 5 fails, the Supabase user is already created and the local transaction cannot
> undo it. Retrying the request will then collide with the duplicate email on the Supabase side.

### `MenuController` + `MenuServiceImpl`

`POST /v1/menus/user`, no body. `getMenusByUsername()` picks how to resolve:

```java
if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
    return repo.getMenusBySupabaseUserId(jwtAuthentication.getToken().getSubject());
}
return repo.getMenusByUsername(authentication.getName());
```

Both queries are native SQL joining `menu_role x user_role x menu x user_data`. The `sub` version carries a
`distinct`, because a user with two roles sharing a menu would otherwise see the option twice.

With no token the authentication is anonymous and the query returns an empty list: the frontend draws a sidenav
with no options and does not fail.

---

## `util/CORS.java`

A filter with `@Order(Ordered.HIGHEST_PRECEDENCE)`, ahead of the security chain. The headers that cannot be
touched:

```java
response.setHeader("Access-Control-Allow-Origin", frontURL);       // concrete origin, never *
response.setHeader("Access-Control-Allow-Credentials", "true");    // without it the cookie never travels
response.setHeader("Access-Control-Expose-Headers", "Set-Cookie");
```

The `OPTIONS` preflight is answered with `200` without continuing down the chain.

`frontURL` is hardcoded to `http://localhost:4200`; `app.front.url` exists in the YAML and the `@Value` line is
commented out, ready to make it configurable.

---

## Configuration

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: https://<project>.supabase.co/auth/v1

app:
  auth:
    mode: cookie            # cookie | bearer  — must match environment.AUTH_MODE
    cookie:
      secure: false         # true in production (HTTPS)
      same-site: Lax        # None if the frontend lives on another domain (requires secure: true)
  supabase:
    url: https://<project>.supabase.co
    anon-key: ${SUPABASE_ANON_KEY:...}
    service-role-key: ${SUPABASE_SERVICE_ROLE_KEY:...}
  front:
    url: ${FRONT_URL:http://localhost:4200}
```

`issuer-uri` and `app.supabase.url` **must point at the same project**. Otherwise Supabase issues a token the
backend rejects for an invalid issuer, and the symptom is a `401` immediately after a successful login.

The default key values are written into the YAML for the course. In any deployment they go through environment
variables; the `${VAR:default}` syntax is already in place for that.

---

## Testing without the frontend

```bash
# 1. Create a user (with the current public-route list, no token needed)
curl -X POST http://localhost:8080/v1/admin/users \
  -H "Content-Type: application/json" \
  -d '{"idUser":1,"email":"admin@test.com","password":"123456","roles":["ADMIN","DBA"]}'

# 2. Login in bearer mode (app.auth.mode: bearer)
curl -X POST http://localhost:8080/login/bearer \
  -H "Content-Type: application/json" \
  -d '{"username":"admin@test.com","password":"123456"}'

# 3. A protected endpoint with the token from step 2
curl http://localhost:8080/auth/user -H "Authorization: Bearer <access_token>"

# 4. The user's menu
curl -X POST http://localhost:8080/v1/menus/user \
  -H "Authorization: Bearer <access_token>" -H "Content-Type: application/json" -d '{}'

# 5. Login in cookie mode (app.auth.mode: cookie), storing the cookie in a file
curl -X POST http://localhost:8080/login -c cookies.txt \
  -H "Content-Type: application/json" \
  -d '{"username":"admin@test.com","password":"123456"}'
curl http://localhost:8080/auth/user -b cookies.txt
```

Changing `app.auth.mode` requires a backend restart: `@ConditionalOnProperty` is evaluated when the context is
built.
