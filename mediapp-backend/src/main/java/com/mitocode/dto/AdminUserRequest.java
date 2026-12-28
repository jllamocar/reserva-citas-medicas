package com.mitocode.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

//idUser es opcional: permite forzar el id (asi se crea el usuario 1 que referencia data.sql)
//username es opcional: si no llega se usa el email
public record AdminUserRequest(
        Integer idUser,
        @NotBlank @Email String email,
        String username,
        @NotBlank @Size(min = 6) String password,
        @NotEmpty List<String> roles
) {
}
