package com.mitocode.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Set;

//Ayudante para autorizar por metodo, por ejemplo: @PreAuthorize("@authorizeLogic.hasAccess('findAll')")
//Hoy nadie lo usa: es el ejemplo de la alternativa a hasAuthority(...) cuando la regla se complica
@Component
public class AuthorizeLogic {

    public boolean hasAccess(String path) {
        Set<String> allowed = switch (path) {
            case "findAll" -> Set.of("ADMIN");
            case "findById" -> Set.of("ADMIN", "USER", "DBA");
            default -> Set.of("ROOT");
        };

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }

        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(allowed::contains);
    }
}
