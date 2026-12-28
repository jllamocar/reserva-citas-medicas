package com.mitocode.dto;

import jakarta.validation.constraints.NotBlank;

//username es el email del usuario en Supabase
public record LoginRequest(
        @NotBlank String username,
        @NotBlank String password
) {
}
