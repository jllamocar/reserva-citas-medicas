package com.mitocode.security;

import com.fasterxml.jackson.annotation.JsonProperty;

//Lo que recibe el cliente en modo bearer. Deja fuera el mapa user, que el frontend no usa
public record BearerLoginResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("refresh_token") String refreshToken,
        @JsonProperty("expires_in") long expiresIn,
        @JsonProperty("expires_at") long expiresAt,
        @JsonProperty("token_type") String tokenType
) {

    public static BearerLoginResponse from(SupabaseSession session) {
        return new BearerLoginResponse(
                session.accessToken(),
                session.refreshToken(),
                session.expiresIn(),
                session.expiresAt(),
                session.tokenType()
        );
    }
}
