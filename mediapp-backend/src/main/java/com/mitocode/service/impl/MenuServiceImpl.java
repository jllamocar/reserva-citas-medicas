package com.mitocode.service.impl;

import com.mitocode.model.Menu;
import com.mitocode.repository.IMenuRepo;
import com.mitocode.service.IMenuService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MenuServiceImpl implements IMenuService {

    private final IMenuRepo repo;

    //El menu es dato: menu_role x user_role x menu. Agregar una opcion es un INSERT, no codigo
    @Override
    public List<Menu> getMenusByUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        //Con token: se busca por el sub (el email puede cambiar, el sub no)
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            return repo.getMenusBySupabaseUserId(jwtAuthentication.getToken().getSubject());
        }

        //Sin token la autenticacion es anonima: la consulta no encuentra nada y devuelve una lista vacia
        if (authentication == null) {
            return List.of();
        }
        return repo.getMenusByUsername(authentication.getName());
    }
}
