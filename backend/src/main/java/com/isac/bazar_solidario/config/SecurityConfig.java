package com.isac.bazar_solidario.config;

import com.isac.bazar_solidario.security.JwtAuthFilter;
import com.isac.bazar_solidario.security.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;

@Configuration
public class SecurityConfig {

    /** Origem do WebView Android. A API usa Bearer, nunca cookies entre origens. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${PUBLIC_APP_URL:https://isac-brecho.vercel.app}") String publicAppUrl) {
        var cors = new CorsConfiguration();
        // No proxy HTTPS do Vercel, a origem pública pode diferir da URL interna do contêiner.
        cors.setAllowedOrigins(List.of("https://localhost", publicAppUrl.replaceAll("/+$", "")));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key"));
        cors.setAllowCredentials(false);
        cors.setMaxAge(3600L);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService) throws Exception {
        http
                .cors(cors -> {})
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // cadastro e login são públicos (é assim que se consegue o token)
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html", "/error").permitAll()
                        .requestMatchers(HttpMethod.POST, "/usuarios", "/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/health", "/health/live").permitAll()
                        .requestMatchers(HttpMethod.GET, "/assets/**", "/brand/**", "/icons/**", "/products/**", "/onboarding/**", "/favicon.ico", "/index.html").permitAll()
                        .requestMatchers(HttpMethod.GET, "/integracoes/mercadolivre/callback").permitAll()
                        .requestMatchers("/integracoes/mercadolivre/**").hasRole("LOJA")
                        .requestMatchers(HttpMethod.POST, "/webhooks/asaas").permitAll()
                        .requestMatchers(HttpMethod.GET, "/pagamentos/configuracao").permitAll()
                        .requestMatchers(HttpMethod.GET, "/auth/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/uploads/**", "/home").permitAll()
                        .requestMatchers(HttpMethod.POST, "/uploads").authenticated()
                        // ── anúncios: leitura pública, gestão só para LOJA ──
                        .requestMatchers(HttpMethod.GET, "/anuncios/meus").hasRole("LOJA")
                        .requestMatchers(HttpMethod.POST, "/pedidos").hasRole("CLIENTE")
                        .requestMatchers("/pedidos/**", "/pedidos").hasAnyRole("CLIENTE", "LOJA")
                        .requestMatchers(HttpMethod.GET, "/lojas/me").hasRole("LOJA")
                        .requestMatchers(HttpMethod.GET, "/anuncios", "/anuncios/*", "/categorias", "/lojas", "/lojas/*", "/lojas/*/catalogo").permitAll()
                        .requestMatchers(HttpMethod.POST, "/anuncios").hasRole("LOJA")
                        .requestMatchers(HttpMethod.PUT, "/anuncios/*").hasRole("LOJA")
                        .requestMatchers(HttpMethod.PATCH, "/anuncios/*/vendido").hasRole("LOJA")
                        .requestMatchers(HttpMethod.PATCH, "/anuncios/*/desativar").hasRole("LOJA")
                        .requestMatchers(HttpMethod.PATCH, "/anuncios/*/ativar").hasRole("LOJA")
                        .requestMatchers(HttpMethod.DELETE, "/anuncios/*").hasRole("LOJA")
                        // ── lojas: gestão só para LOJA ──
                        .requestMatchers(HttpMethod.PUT, "/lojas/me").hasRole("LOJA")
                        .requestMatchers(HttpMethod.GET, "/lojas/me").hasRole("LOJA")
                        // ── encontros ──
                        .requestMatchers(HttpMethod.GET, "/encontros", "/encontros/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/encontros").hasRole("LOJA")
                        .requestMatchers(HttpMethod.PUT, "/encontros/*").hasRole("LOJA")
                        .requestMatchers(HttpMethod.PATCH, "/encontros/*/cancelar").hasRole("LOJA")
                        .anyRequest().authenticated()
                )
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> {
                    res.setStatus(HttpStatus.UNAUTHORIZED.value());
                    res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    res.setCharacterEncoding("UTF-8");
                    res.getWriter().write("{\"status\":401,\"erro\":\"Não autenticado: envie o token no cabeçalho Authorization: Bearer <token>\"}");
                }))
                .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
