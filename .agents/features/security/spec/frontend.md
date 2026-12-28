# Security — Frontend

Companion to [`spec.md`](spec.md). The detail of the Angular side: what each file does, and the trap in each
one. The reasoning behind the choices is in the main spec.

---

## Configuration

```ts
// src/environments/environment.ts  and  environment.development.ts
export const environment = {
    HOST: 'http://localhost:8080',
    RETRY: 3,
    AUTH_MODE: 'cookie' as AuthMode   // 'cookie' | 'bearer'
};
```

`AUTH_MODE` mirrors the backend's `app.auth.mode`, and **both have to say the same thing**. The type lives in
`model/auth-mode.ts` so a typo does not compile.

The two environment files must be kept aligned: development uses `environment.development.ts`, and nearly every
service imports **that** file directly, not the production one.

---

## Login flow

Three files, one responsibility each.

### `forms/login.form.ts`

The form built on the signals API (`@angular/forms/signals`):

```ts
readonly form = form(this.model, (path) => {
  required(path.username);
  email(path.username);
  required(path.password);
  minLength(path.password, 3);
});
```

It is `@Service({ autoProvided: false })` and provided by the component, so every visit to the screen starts
with an empty form.

### `stores/login.store.ts`

State and navigation:

```ts
login(username: string, password: string) {
  this.$loggingIn.set(true);

  this.loginService.login(username, password).pipe(
    finalize(() => this.$loggingIn.set(false)),
  ).subscribe(() => {
    this.router.navigate(['/pages/dashboard']);
  });
}
```

**`$loggingIn` is cleared in `finalize`, never in an `error` callback.** `serverErrorInterceptor` turns
failures into `EMPTY`: the subscriber gets `complete` and never `error`, so clearing it in `error` would leave
the button disabled forever after one failed login.

Because the interceptor swallows the error, navigation only happens when a response actually arrived. A `401`
raises the snackbar and the screen stays where it is.

### `services/login.service.ts`

The only class that knows about both ways of authenticating:

```ts
login(username: string, password: string): Observable<boolean> {
  const body: ILoginRequest = { username, password };

  if (environment.AUTH_MODE === 'bearer') {
    return this.http.post<BearerLoginResponse>(this.bearerLoginUrl, body).pipe(
      tap(response => sessionStorage.setItem(TOKEN_NAME, response.access_token)),
      map(() => true),
    );
  }

  return this.http.post<boolean>(this.loginUrl, body);   // cookie: the token never reaches JS
}
```

`logout()` calls `/auth/logout` and clears `sessionStorage` in a `tap`. It clears it always, even in cookie
mode: it costs nothing and avoids leaving a stale token behind if the mode changed between sessions.

`userInfoUrl` is exposed as a public property because `DashboardStore` consumes it with `httpResource`, which
needs the URL rather than an `Observable`.

---

## Interceptors

Registered in `app.config.ts`, **in this order**:

```ts
provideHttpClient(
  withInterceptors([credentialsInterceptor, bearerTokenInterceptor, serverErrorInterceptor]),
)
```

The order is not cosmetic: `serverErrorInterceptor` goes last so it wraps the two that modify the request, and
therefore sees every error.

### `credentialsInterceptor`

Four lines, and without them cookie mode does not work:

```ts
const cloned = req.clone({ withCredentials: true });
```

`withCredentials` is what allows the browser to send and store cookies on cross-origin requests
(`:4200` → `:8080`). It applies to every request; in bearer mode there is simply no cookie to send.

### `bearerTokenInterceptor`

Returns early when the mode is not `bearer` and when there is no stored token. When it does apply, it adds the
header:

```ts
const cloned = req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
```

The token is kept in `sessionStorage`, not `localStorage`: it dies with the tab.

### `serverErrorInterceptor`

It does three things:

1. **Retries `GET` requests only**, `environment.RETRY` times. Repeating a `POST` would duplicate records.
2. Turns a `200` carrying `{ error: true, errorMessage }` into an error.
3. Translates the status into a snackbar and returns `EMPTY`.

The branch that matters for this feature:

```ts
} else if (err.status === 401) {
  snackBar.open('No autorizado', 'ERROR 401', { duration: 5000 });
  router.navigate(['/login']);
}
```

This is the application's **only** automatic redirect to login. It covers a token expiring mid-session: the
next call returns `401` and the user ends up on the login screen with a message.

The consequence for any code subscribing to an HTTP call: **the error never reaches `.subscribe()`**. Only
`complete` does. Any loading state must be cleared in `finalize`.

---

## Menu and layout

`LayoutComponent` loads the menu once, on construction:

```ts
protected $menus = toSignal(this.menuService.getMenusByUser(), { initialValue: [] });
```

and renders it with a `@for` over `$menus()`, using `icon`, `name` and `url` exactly as they come from the
database. Adding an option is an `INSERT` into `menu` + `menu_role`; this file is not touched.

The **Logout** button in the top menu calls `loginService.logout()` and navigates to `/login`. The navigation
does not wait for the response: the cookie is already being invalidated server-side, and sitting on `/pages`
meanwhile would be worse.

Below the `@for` there is a static **Medicamentos** entry that belongs to the RAG feature. It is there because
that option does not exist in the `menu` table; it is not part of this feature and should not be read as the
pattern to follow.

---

## Route guard

`guard/cert.guard.ts` is applied to every route in `pages.routes.ts` through `canActivate: [certGuard]`, but
today **its body returns `true`**. The full version is written and commented out inside the same file:

```ts
return menuService.getMenusByUser().pipe(
  map((data: Menu[]) => {
    const hasAccess = data.some(menu => state.url.startsWith(menu.url));
    if (!hasAccess) { router.navigate(['/pages/not-403']); return false; }
    return true;
  })
);
```

The idea: the user's menu **is** the permission list — if the URL is not in it, no entry. While it keeps
returning `true`, route protection is visual only: the option is hidden from the sidenav, but typing the URL by
hand works. `Not403Component` and its `/pages/not-403` route already exist, waiting for it to be switched on.

Turning it back on costs uncommenting the block; the real cost is one `/v1/menus/user` call per navigation,
which is solved by caching the menu in a shared store.

---

## The authenticated user on screen

`stores/dashboard.store.ts` reads the user with `httpResource`:

```ts
readonly userInfoResource = httpResource<{ username: string }>(
  () => this.loginService.userInfoUrl,
  { defaultValue: { username: '' } },
);
```

Here `httpResource` is the right tool — rather than a subscription with `finalize` as in `LoginStore` — because
it is a plain read, with no loading state of its own and no manual retry, and `defaultValue` covers the case
where the call fails.

---

## Common failures

| Symptom | Usual cause |
| --- | --- |
| Login returns `200` but everything after it is `401` | `AUTH_MODE` and `app.auth.mode` do not match |
| The cookie never shows up in the browser | `credentialsInterceptor` missing, or CORS answering with `*` as the origin |
| CORS error on the preflight | the frontend is not on `http://localhost:4200`, the origin `CORS.java` pins |
| The sidenav comes out empty | `data.sql` not loaded, or the user has no `user_role` rows |
| The login button stays disabled after a failure | `$loggingIn` cleared in `error` instead of `finalize` |
| A `401` does not redirect to login | `serverErrorInterceptor` is not last in the list |
