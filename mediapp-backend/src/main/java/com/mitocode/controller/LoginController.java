package com.mitocode.controller;

import com.mitocode.dto.LoginRequest;
import com.mitocode.security.BearerLoginResponse;
import com.mitocode.security.CookieBearerTokenResolver;
import com.mitocode.security.ISupabaseService;
import com.mitocode.security.SupabaseSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

//Sin @RequestMapping a nivel de clase: las rutas son absolutas
@RestController
@RequiredArgsConstructor
public class LoginController {

    private final ISupabaseService supabaseService;
    private final BearerTokenResolver bearerTokenResolver;

    @Value("${app.auth.cookie.secure:false}")
    private boolean secureCookie;

    @Value("${app.auth.cookie.same-site:Lax}")
    private String sameSite;

    //Modo cookie: el token nunca llega a JavaScript, viaja en una cookie HttpOnly
    @PostMapping("/login")
    public ResponseEntity<Boolean> login(@Valid @RequestBody LoginRequest request) {
        try {
            SupabaseSession session = supabaseService.login(request.username(), request.password());

            ResponseCookie cookie = ResponseCookie.from(CookieBearerTokenResolver.COOKIE_NAME, session.accessToken())
                    .httpOnly(true)                 // JavaScript no puede leerla
                    .secure(secureCookie)           // app.auth.cookie.secure
                    .path("/")
                    .sameSite(sameSite)             // app.auth.cookie.same-site
                    .maxAge(Duration.ofSeconds(session.expiresIn()))
                    .build();

            return ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE, cookie.toString())
                    .body(true);
        } catch (Exception e) {
            //401 sin cuerpo: no se le dice al cliente si el email existe
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
    }

    //Modo bearer (didactico, para Postman): el token vuelve en el cuerpo
    @PostMapping("/login/bearer")
    public ResponseEntity<BearerLoginResponse> loginBearer(@Valid @RequestBody LoginRequest request) {
        try {
            SupabaseSession session = supabaseService.login(request.username(), request.password());
            return ResponseEntity.ok(BearerLoginResponse.from(session));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
    }

    //Siempre limpia la cookie: el logout local no puede depender de que Supabase responda
    @GetMapping("/auth/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        try {
            String token = bearerTokenResolver.resolve(request);
            if (token != null) {
                supabaseService.logout(token);
            }
        } catch (Exception ignored) {
            //Vacio a proposito
        }

        ResponseCookie cookie = ResponseCookie.from(CookieBearerTokenResolver.COOKIE_NAME, "")
                .httpOnly(true)
                .secure(secureCookie)
                .path("/")
                .sameSite(sameSite)
                .maxAge(0)
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .build();
    }

    //Requiere token: getName() es el email gracias a setPrincipalClaimName("email")
    @GetMapping("/auth/user")
    public ResponseEntity<Map<String, String>> getUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return ResponseEntity.ok(Map.of("username", authentication.getName()));
    }
}
