package com.mitocode.controller;

import com.mitocode.dto.AdminUserRequest;
import com.mitocode.dto.AdminUserResponse;
import com.mitocode.service.IAdminUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

//Crea el usuario en Supabase y la fila local en una sola operacion
//OJO: hoy es publico en WebSecurityConfig; deberia restringirse a ADMIN (@PreAuthorize("hasAuthority('ADMIN')"))
@RestController
@RequestMapping("/v1/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final IAdminUserService service;

    @PostMapping
    public ResponseEntity<AdminUserResponse> create(@Valid @RequestBody AdminUserRequest request) {
        return ResponseEntity.ok(service.create(request));
    }
}
