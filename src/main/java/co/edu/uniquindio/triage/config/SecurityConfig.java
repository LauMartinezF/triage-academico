package co.edu.uniquindio.triage.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(session ->
                    session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Públicos
                .requestMatchers("/auth/**").permitAll()
                .requestMatchers("/swagger-ui/**", "/api-docs/**", "/swagger-ui.html").permitAll()
                .requestMatchers("/actuator/**").permitAll()
                .requestMatchers("/h2-console/**").permitAll()

                // Solicitudes: crear y consultar — cualquier autenticado
                .requestMatchers(HttpMethod.POST,  "/solicitudes").authenticated()
                .requestMatchers(HttpMethod.GET,   "/solicitudes").authenticated()
                .requestMatchers(HttpMethod.GET,   "/solicitudes/**").authenticated()

                // Operaciones de gestión — solo GESTOR o ADMINISTRADOR
                .requestMatchers(HttpMethod.PATCH, "/solicitudes/*/clasificacion")
                        .hasAnyRole("GESTOR_SOLICITUDES", "ADMINISTRADOR")
                .requestMatchers(HttpMethod.PUT,   "/solicitudes/*/prioridad")
                        .hasAnyRole("GESTOR_SOLICITUDES", "ADMINISTRADOR")
                .requestMatchers(HttpMethod.PATCH, "/solicitudes/*/estado")
                        .hasAnyRole("GESTOR_SOLICITUDES", "ADMINISTRADOR")
                .requestMatchers(HttpMethod.POST,  "/solicitudes/*/cierre")
                        .hasAnyRole("GESTOR_SOLICITUDES", "ADMINISTRADOR")

                // IA — cualquier autenticado
                .requestMatchers("/solicitudes/*/ia/**").authenticated()
                .requestMatchers("/solicitudes/ia/**").authenticated()

                // Usuarios — administrador gestiona, todos pueden consultar su propio perfil
                .requestMatchers(HttpMethod.POST, "/usuarios").hasRole("ADMINISTRADOR")
                .requestMatchers(HttpMethod.GET,  "/usuarios").hasAnyRole("GESTOR_SOLICITUDES", "ADMINISTRADOR")
                .requestMatchers(HttpMethod.GET,  "/usuarios/**").authenticated()

                // Historial
                .requestMatchers(HttpMethod.GET, "/historial/**").authenticated()

                .anyRequest().authenticated()
            )
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:4200", "http://localhost:3000"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
