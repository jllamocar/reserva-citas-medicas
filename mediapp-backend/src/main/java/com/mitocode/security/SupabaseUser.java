package com.mitocode.security;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

//Supabase devuelve muchos mas campos y cambian entre versiones: solo interesan id y email
@JsonIgnoreProperties(ignoreUnknown = true)
public record SupabaseUser(
        String id,
        String email
) {
}
