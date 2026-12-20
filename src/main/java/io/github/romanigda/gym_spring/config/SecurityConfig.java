package io.github.romanigda.gym_spring.config;

import io.github.romanigda.gym_spring.security.GymAuthenticationProvider;
import io.github.romanigda.gym_spring.security.JwtTokenService;
import io.github.romanigda.gym_spring.security.SecurityErrorHandler;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.CompositeLogoutHandler;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    public Clock securityClock() {
        return Clock.systemUTC();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    public AuthenticationManager authenticationManager(GymAuthenticationProvider provider) {
        return new ProviderManager(provider);
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public LogoutHandler jwtLogoutHandler(JwtTokenService jwtTokenService) {
        var contextLogoutHandler = new SecurityContextLogoutHandler();
        contextLogoutHandler.setSecurityContextRepository(new NullSecurityContextRepository());
        return new CompositeLogoutHandler(
                (request, response, authentication) -> {
                    if (!(authentication instanceof JwtAuthenticationToken jwt)) {
                        throw new AuthenticationCredentialsNotFoundException("Authentication required");
                    }
                    jwtTokenService.revoke(jwt.getToken());
                },
                contextLogoutHandler);
    }

    @Bean
    @Order(1)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public SecurityFilterChain publicFilterChain(HttpSecurity http) throws Exception {
        var paths = PathPatternRequestMatcher.withDefaults();
        return statelessApi(http)
                .securityMatcher(new OrRequestMatcher(
                        paths.matcher(HttpMethod.POST, "/auth/login"),
                        paths.matcher(HttpMethod.POST, "/trainees"),
                        paths.matcher(HttpMethod.POST, "/trainers"),
                        paths.matcher("/swagger-ui.html"), paths.matcher("/swagger-ui/**"), paths.matcher("/v3/api-docs/**"),
                        paths.matcher("/actuator"), paths.matcher("/actuator/health/**"), paths.matcher("/actuator/prometheus")))
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtTokenService jwtTokenService,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        SecurityErrorHandler errorHandler = new SecurityErrorHandler(exceptionResolver);
        return statelessApi(http)
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/logout").authenticated()
                        .requestMatchers("/trainees/**").hasRole("TRAINEE")
                        .requestMatchers("/trainers/**").hasRole("TRAINER")
                        .requestMatchers(HttpMethod.POST, "/trainings").hasRole("TRAINER")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtTokenService::authenticate))
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(errorHandler).accessDeniedHandler(errorHandler))
                .build();
    }

    private HttpSecurity statelessApi(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                // The REST logout endpoint invokes jwtLogoutHandler after bearer authentication.
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable);
    }
}
