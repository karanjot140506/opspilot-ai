
package opspilot_backend.auth.config;

import opspilot_backend.auth.service.CustomUserDetailsService;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;

@EnableMethodSecurity
@Configuration
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final CorrelationIdFilter correlationIdFilter;
    private final CustomUserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.security.cors.allowed-origins:http://localhost:5173}")
    private String allowedCorsOrigins;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            CorrelationIdFilter correlationIdFilter,
            CustomUserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder) {

        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.correlationIdFilter = correlationIdFilter;
        this.userDetailsService = userDetailsService;
        this.passwordEncoder = passwordEncoder;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .headers(headers -> {
                headers.contentTypeOptions(contentType -> {});
                headers.frameOptions(frame -> frame.deny());
                headers.referrerPolicy(referrer -> referrer
                        .policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN));
                headers.permissionsPolicy(permissions ->
                        permissions.policy("camera=(), microphone=(), geolocation=()"));
                headers.contentSecurityPolicy(csp ->
                        csp.policyDirectives("object-src 'none'; base-uri 'self'; frame-ancestors 'none'"));
            })
            .sessionManagement(session ->
                    session.sessionCreationPolicy(
                            SessionCreationPolicy.STATELESS
                    )
            )
            .authorizeHttpRequests(auth -> auth

                    .requestMatchers("/api/auth/**").permitAll()

                    .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                    // Container orchestration probes expose status only; health details remain role-restricted.
                    .requestMatchers("/actuator/health/liveness", "/actuator/health/readiness").permitAll()

                    .requestMatchers("/api/admin/**").hasRole("ADMIN")

                    .requestMatchers(HttpMethod.DELETE, "/api/knowledge/documents/**")
                    .hasRole("ADMIN")

                    .requestMatchers(HttpMethod.POST, "/api/knowledge/documents")
                    .hasAnyRole("MANAGER", "ADMIN")

                    .requestMatchers(HttpMethod.POST, "/api/team-members")
                    .hasAnyRole("MANAGER", "ADMIN")

                    .requestMatchers(HttpMethod.PATCH,
                            "/api/incidents/*/assign",
                            "/api/incidents/*/priority")
                    .hasAnyRole("MANAGER", "ADMIN")

                    .requestMatchers(HttpMethod.POST, "/api/ai/test-embedding")
                    .hasRole("ADMIN")

                    .requestMatchers(
                            HttpMethod.DELETE,
                            "/api/incidents/**"
                    ).hasRole("ADMIN")

                    .requestMatchers("/api/**").authenticated()

                    .anyRequest().authenticated()
            )
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(
                    jwtAuthenticationFilter,
                    UsernamePasswordAuthenticationFilter.class
            )
            .addFilterBefore(
                    correlationIdFilter,
                    JwtAuthenticationFilter.class
            )
            .addFilterAfter(
                    new ApiRateLimitFilter(),
                    CorrelationIdFilter.class
            );

        return http.build();
    }

    @Bean
    public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilterRegistration() {
        FilterRegistrationBean<CorrelationIdFilter> registration =
                new FilterRegistrationBean<>(correlationIdFilter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(userDetailsService);

        provider.setPasswordEncoder(passwordEncoder);

        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration)
            throws Exception {

        return configuration.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration configuration = new CorsConfiguration();

        List<String> trustedOrigins = Arrays.stream(allowedCorsOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .distinct()
                .toList();

        if (trustedOrigins.isEmpty() || trustedOrigins.contains("*")) {
            throw new IllegalStateException(
                    "app.security.cors.allowed-origins must contain explicit trusted origins; wildcard origins are not allowed with credentials");
        }
        configuration.setAllowedOrigins(trustedOrigins);

        configuration.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        );

        configuration.setAllowedHeaders(
                List.of("Authorization", "Content-Type", CorrelationIdFilter.HEADER_NAME)
        );
        configuration.setExposedHeaders(List.of(CorrelationIdFilter.HEADER_NAME));

        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }
}
