package com.compadres.shared.security;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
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
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Value("${app.security.allowed-origins:http://localhost:3000}")
    private List<String> allowedOrigins;

    @Bean
    public RestAuthenticationEntryPoint restAuthenticationEntryPoint(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
        return new RestAuthenticationEntryPoint(exceptionResolver);
    }

    @Bean
    public RestAccessDeniedHandler restAccessDeniedHandler(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
        return new RestAccessDeniedHandler(exceptionResolver);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler) throws Exception {
        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authz -> authz
                        // Inicio de sesión: público (el token se emite solo si la cuenta está activa).
                        .requestMatchers("/auth/login").permitAll()
                        // Auto-registro público de clientes: la cuenta queda pendiente y NO se emite token.
                        .requestMatchers("/auth/signup").permitAll()
                        // Recuperación de contraseña y activación de cuentas mediante código OTP temporal: público.
                        .requestMatchers("/auth/forgot-password", "/auth/reset-password", "/auth/otp/send", "/auth/otp/verify").permitAll()
                        // Alta de clientes: exclusiva del personal (empleados de la empresa).
                        .requestMatchers("/auth/register").hasRole("EMPLOYEE")
                        // Gestión de clientes: listado, alta, edición y baja son del personal.
                        // (Las direcciones, firma digital y la consulta de un usuario permiten también al titular.)
                        .requestMatchers(HttpMethod.GET, "/users/clients").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.POST, "/users").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.PATCH, "/users/*/signature").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/users/*").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.DELETE, "/users/*").hasRole("EMPLOYEE")
                        // Gestión de proyectos: el personal es quien da de alta proyectos,
                        // avanza la máquina de estados, adjunta imágenes y ordena el portafolio.
                        .requestMatchers(HttpMethod.POST, "/projects").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.POST, "/projects/status").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.POST, "/projects/images/create").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.PUT, "/projects/images/*/portfolio/order").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.PUT, "/projects/*/portfolio-visibility").hasRole("EMPLOYEE")
                        // Listado de los clientes a cargo de un empleado: exclusivo del personal.
                        .requestMatchers(HttpMethod.GET, "/projects/*/details-client").hasRole("EMPLOYEE")
                        // Catálogos: consulta pública para el portafolio; mutaciones exclusivas de ADMIN.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/categories/all",
                                "/materials/all",
                                "/chapes/all",
                                "/colors/all",
                                "/tags/all").permitAll()
                        .requestMatchers(
                                "/categories/**",
                                "/materials/**",
                                "/chapes/**",
                                "/colors/**",
                                "/tags/**").hasRole("ADMIN")
                        // Contratos: alta, edición/firma y baja son del personal (EMPLOYEE / ADMIN).
                        .requestMatchers(HttpMethod.POST, "/contracts").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.PATCH, "/contracts/*").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.DELETE, "/contracts/*").hasRole("EMPLOYEE")
                        // Pagos: registro, liquidación y baja son del personal (EMPLOYEE / ADMIN).
                        .requestMatchers(HttpMethod.POST, "/payments", "/payment").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.PATCH, "/payments/*/pay").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.DELETE, "/payments/*").hasRole("EMPLOYEE")
                        // Imágenes: subida y eliminación son del personal; el renderizado (/images/file/**) es público.
                        .requestMatchers(HttpMethod.POST, "/images").hasRole("EMPLOYEE")
                        .requestMatchers(HttpMethod.DELETE, "/images/*").hasRole("EMPLOYEE")
                        // El resto de /projects y /projectusers exige token; la propiedad del
                        // recurso se valida en ProjectService (participantes del proyecto).
                        .requestMatchers("/public/**").permitAll()
                        .requestMatchers("/images/file/**", "/file/**").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
