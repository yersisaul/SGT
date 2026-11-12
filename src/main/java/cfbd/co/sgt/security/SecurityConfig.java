package cfbd.co.sgt.security;

import java.io.IOException;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.fasterxml.jackson.databind.ObjectMapper;

import cfbd.co.sgt.dto.ErrorResponse;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Seguridad stateless basada en JWT. Todo endpoint requiere autenticación
 * salvo /api/auth/login, POST /api/auth/registro-cliente, POST
 * /api/auth/registro/codigo, POST /api/auth/registro, POST
 * /api/auth/password/recuperar[/codigo] y GET
 * /api/public/web/** (sitio web público). La autorización fina por permiso se aplica con
 * @PreAuthorize en cada Controller (ver UsuarioController).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RateLimitFilter rateLimitFilter;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.cors.allowed-origins:http://localhost:4200}")
    private List<String> corsAllowedOrigins;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                           RateLimitFilter rateLimitFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.rateLimitFilter = rateLimitFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                    // El re-despacho ASYNC del stream SSE ya fue autorizado en la petición original.
                    .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                    .requestMatchers("/api/auth/login").permitAll()
                    // Auto-registro de clientes desde el sitio web (cuenta deshabilitada).
                    .requestMatchers(HttpMethod.POST, "/api/auth/registro-cliente").permitAll()
                    // Registro desde el login: código de verificación por correo y alta.
                    .requestMatchers(HttpMethod.POST, "/api/auth/registro/codigo", "/api/auth/registro").permitAll()
                    // "Olvidé mi contraseña": código al correo y restablecimiento.
                    .requestMatchers(HttpMethod.POST, "/api/auth/password/recuperar/codigo", "/api/auth/password/recuperar").permitAll()
                    // Sitio web público: solo lectura y solo contenido publicado
                    // (cada service filtra por publicado). Cualquier otro método → 401.
                    .requestMatchers(HttpMethod.GET, "/api/public/web/**").permitAll()
                    // Documentación de la API (springdoc/swagger-ui), no datos de negocio.
                    .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                    .anyRequest().authenticated())
            .exceptionHandling(ex -> ex
                    .authenticationEntryPoint(this::handleUnauthorized)
                    .accessDeniedHandler(this::handleForbidden))
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(rateLimitFilter, JwtAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(corsAllowedOrigins);
        // PATCH: publicar/despublicar contenido web, estado de novedades y habilitación de usuarios.
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    private void handleUnauthorized(HttpServletRequest request, HttpServletResponse response,
                                     AuthenticationException authException) throws IOException {
        writeError(response, HttpStatus.UNAUTHORIZED, "No autenticado: token ausente, inválido o expirado.");
    }

    private void handleForbidden(HttpServletRequest request, HttpServletResponse response,
                                  AccessDeniedException accessDeniedException) throws IOException {
        writeError(response, HttpStatus.FORBIDDEN, "No tiene permiso para realizar esta operación.");
    }

    private void writeError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/json");
        objectMapper.writeValue(response.getWriter(), new ErrorResponse(status.value(), message));
    }
}
