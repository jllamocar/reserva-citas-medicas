package com.mitocode.security;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

//Respuesta cruda de Supabase en /auth/v1/token?grant_type=password
@JsonIgnoreProperties(ignoreUnknown = true)
public record SupabaseSession(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("refresh_token") String refreshToken,
        @JsonProperty("expires_in") long expiresIn,
        @JsonProperty("expires_at") long expiresAt,
        @JsonProperty("token_type") String tokenType,
        Map<String, Object> user
) {
}
