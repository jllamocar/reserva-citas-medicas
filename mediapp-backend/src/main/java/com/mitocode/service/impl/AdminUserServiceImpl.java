package com.mitocode.service.impl;

import com.mitocode.dto.AdminUserRequest;
import com.mitocode.dto.AdminUserResponse;
import com.mitocode.model.Role;
import com.mitocode.repository.IRoleRepo;
import com.mitocode.repository.IUserRepo;
import com.mitocode.security.ISupabaseService;
import com.mitocode.security.SupabaseUser;
import com.mitocode.service.IAdminUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements IAdminUserService {

    private final IUserRepo userRepo;
    private final IRoleRepo roleRepo;
    private final ISupabaseService supabaseService;

    //Punto debil conocido: si falla el paso 5, el usuario ya existe en Supabase y esta transaccion no puede deshacerlo
    @Override
    @Transactional
    public AdminUserResponse create(AdminUserRequest request) {
        //1. Sin username se usa el email
        String username = (request.username() == null || request.username().isBlank())
                ? request.email()
                : request.username();

        //2. username unico
        if (userRepo.existsByUsername(username)) {
            throw new IllegalArgumentException("USERNAME ALREADY EXISTS: " + username);
        }

        //3. Todos los roles deben existir antes de tocar Supabase
        Set<String> requested = new HashSet<>(request.roles());
        List<Role> roles = roleRepo.findByNameIn(requested);
        if (roles.size() != requested.size()) {
            throw new IllegalArgumentException("UNKNOWN ROLE IN: " + requested);
        }

        //4. Usuario en Supabase (aqui vive el password, nunca en user_data)
        SupabaseUser supabaseUser = supabaseService.createAuthUser(request.email(), request.password(), username);

        //5. Fila local con el sub de Supabase. idUser se puede forzar; si no llega, MAX(id_user) + 1
        Integer idUser = request.idUser() != null ? request.idUser() : userRepo.getNextId();
        userRepo.insertUser(idUser, username, supabaseUser.id(), true);
        roles.forEach(role -> userRepo.insertUserRole(idUser, role.getIdRole()));

        return new AdminUserResponse(
                idUser,
                username,
                supabaseUser.id(),
                true,
                roles.stream().map(Role::getName).toList()
        );
    }
}
