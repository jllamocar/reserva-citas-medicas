package com.mitocode.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

//El backend nunca guarda passwords: la identidad la resuelve Supabase Auth por HTTP
@Service
public class SupabaseServiceImpl implements ISupabaseService {

    private final RestClient restClient = RestClient.create();

    @Value("${app.supabase.url}")
    private String supabaseUrl;

    @Value("${app.supabase.anon-key}")
    private String anonKey;

    //Salta todas las reglas de Supabase: solo se usa aqui, solo para crear usuarios, y nunca sale del servidor
    @Value("${app.supabase.service-role-key}")
    private String serviceRoleKey;

    @Override
    public SupabaseSession login(String email, String password) {
        try {
            SupabaseSession session = restClient.post()
                    .uri(supabaseUrl + "/auth/v1/token?grant_type=password")
                    .header("apikey", anonKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("email", email, "password", password))
                    .retrieve()
                    .body(SupabaseSession.class);

            if (session == null || session.accessToken() == null) {
                throw new BadCredentialsException("Invalid credentials");
            }
            return session;
        } catch (RestClientException e) {
            //No se expone el motivo: no se le dice a un atacante si el email existe
            throw new BadCredentialsException("Invalid credentials", e);
        }
    }

    @Override
    public SupabaseUser createAuthUser(String email, String password, String username) {
        try {
            SupabaseUser user = restClient.post()
                    .uri(supabaseUrl + "/auth/v1/admin/users")
                    .header("apikey", serviceRoleKey)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceRoleKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    //email_confirm: el usuario queda activo sin pasar por el correo de confirmacion
                    .body(Map.of(
                            "email", email,
                            "password", password,
                            "email_confirm", true,
                            "user_metadata", Map.of("username", username)
                    ))
                    .retrieve()
                    .body(SupabaseUser.class);

            if (user == null || user.id() == null) {
                throw new IllegalArgumentException("SUPABASE DID NOT RETURN THE USER");
            }
            return user;
        } catch (RestClientException e) {
            throw new IllegalArgumentException("SUPABASE USER COULD NOT BE CREATED", e);
        }
    }

    @Override
    public void logout(String accessToken) {
        try {
            restClient.post()
                    .uri(supabaseUrl + "/auth/v1/logout")
                    .header("apikey", anonKey)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new IllegalStateException("SUPABASE LOGOUT FAILED", e);
        }
    }
}
