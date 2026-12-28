package com.mitocode.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.stereotype.Component;

//Modo cookie (por defecto): el token viaja en la cookie HttpOnly "jwt", JavaScript no puede leerla
@Component
@ConditionalOnProperty(name = "app.auth.mode", havingValue = "cookie", matchIfMissing = true)
public class CookieBearerTokenResolver implements BearerTokenResolver {

    public static final String COOKIE_NAME = "jwt";

    @Override
    public String resolve(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            //Una cookie vacia (la que deja el logout) cuenta como sin token
            if (COOKIE_NAME.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
