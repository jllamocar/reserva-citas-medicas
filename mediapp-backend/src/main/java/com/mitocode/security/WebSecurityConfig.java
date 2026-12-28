package com.mitocode.security;

import com.mitocode.model.User;
import com.mitocode.repository.IUserRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

//El backend es Resource Server: solo VALIDA el JWT que firma Supabase (issuer-uri), nunca lo genera
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class WebSecurityConfig {

    //Cookie o header segun app.auth.mode: solo uno de los dos beans existe en el contexto
    private final BearerTokenResolver bearerTokenResolver;
    private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;
    private final IUserRepo userRepo;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                //API stateless consumida por una SPA
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/login", "/login/bearer", "/auth/logout").permitAll()
                        //"public in config" segun el contrato del spec. /v1/admin/users DEBERIA ser solo ADMIN
                        .requestMatchers("/v1/menus/user", "/v1/admin/users").permitAll()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex.authenticationEntryPoint(restAuthenticationEntryPoint))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .bearerTokenResolver(bearerTokenResolver)
                        .authenticationEntryPoint(restAuthenticationEntryPoint)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                );

        return http.build();
    }

    //Autoridades = scope del token + claim "role" (authenticated) + roles locales de user_role
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter scopeConverter = new JwtGrantedAuthoritiesConverter();

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Collection<GrantedAuthority> authorities = new ArrayList<>(scopeConverter.convert(jwt));
            authorities.addAll(getRoleAuthorities(jwt));
            authorities.addAll(getLocalRoleAuthorities(jwt));
            return authorities;
        });
        //authentication.getName() devuelve el email y no el UUID: de ahi sale GET /auth/user
        converter.setPrincipalClaimName("email");
        return converter;
    }

    //Supabase pone role = "authenticated" a todos: no distingue un ADMIN de un USER
    private List<GrantedAuthority> getRoleAuthorities(Jwt jwt) {
        String role = jwt.getClaimAsString("role");
        if (role == null || role.isBlank()) {
            return List.of();
        }
        return List.of(new SimpleGrantedAuthority(role));
    }

    //Se lee en cada peticion: cambiar permisos es un UPDATE en la BD, no reemitir el token
    //Usuario inexistente o enabled = false -> ninguna autoridad local (token valido que no abre nada)
    private List<GrantedAuthority> getLocalRoleAuthorities(Jwt jwt) {
        User user = userRepo.findOneBySupabaseUserId(jwt.getSubject());
        if (user == null || !user.isEnabled() || user.getRoles() == null) {
            return List.of();
        }
        return user.getRoles().stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(role.getName()))
                .toList();
    }
}
