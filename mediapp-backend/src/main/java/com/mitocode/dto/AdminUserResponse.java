package com.mitocode.dto;

import java.util.List;

//Nunca incluye el password
public record AdminUserResponse(
        Integer idUser,
        String username,
        String supabaseUserId,
        boolean enabled,
        List<String> roles
) {
}
