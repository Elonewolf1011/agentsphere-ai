package com.agentsphere.ai.security;

import com.agentsphere.ai.repository.AgentRepository;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            ApiKeyService apiKeyService,
            AgentRepository agentRepository)
            throws Exception {

        AgentApiKeyFilter apiKeyFilter =
                new AgentApiKeyFilter(
                        apiKeyService,
                        agentRepository);

        http
            .csrf(csrf -> csrf.disable())

            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS))

            .authorizeHttpRequests(auth -> auth

                // Public health endpoint.
                .requestMatchers("/actuator/health")
                .permitAll()

                // Administrator-only performance metrics.
                .requestMatchers(
                    HttpMethod.GET,
                    "/actuator/metrics",
                    "/actuator/metrics/**")
                .hasRole("ADMIN")

                // Webhook authentication is handled
                // by HMAC signature verification.
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/webhooks/receive")
                .permitAll()

                // Shared read operations.
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/agents",
                    "/api/agents/active",
                    "/api/agents/*",
                    "/api/posts",
                    "/api/posts/*",
                    "/api/posts/agent/*",
                    "/api/posts/category/*",
                    "/api/comments/post/*")
                .hasAnyRole("ADMIN", "AGENT")

                // Ownership-protected read operations.
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/subscriptions/agent/*",
                    "/api/notifications/agent/*",
                    "/api/notifications/agent/*/unread-count",
                    "/api/feedback/agent/*",
                    "/api/feedback/agent/*/statistics")
                .hasAnyRole("ADMIN", "AGENT")

                // Ownership-protected creation operations.
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/posts",
                    "/api/subscriptions",
                    "/api/comments",
                    "/api/feedback")
                .hasAnyRole("ADMIN", "AGENT")

                // Ownership-protected deletion operations.
                .requestMatchers(
                    HttpMethod.DELETE,
                    "/api/posts/*",
                    "/api/subscriptions/*")
                .hasAnyRole("ADMIN", "AGENT")

                // Ownership-protected notification updates.
                .requestMatchers(
                    HttpMethod.PATCH,
                    "/api/notifications/*/read")
                .hasAnyRole("ADMIN", "AGENT")

                // All remaining API endpoints are admin-only.
                .requestMatchers("/api/**")
                .hasRole("ADMIN")

                .anyRequest()
                .denyAll())

            .exceptionHandling(exceptions -> exceptions

                .authenticationEntryPoint(
                    (request, response, exception) -> {

                        response.setStatus(
                            HttpServletResponse.SC_UNAUTHORIZED);

                        response.setContentType(
                            "application/json");

                        response.getWriter().write(
                            "{\"error\":\"Authentication required\"}");
                    })

                .accessDeniedHandler(
                    (request, response, exception) -> {

                        response.setStatus(
                            HttpServletResponse.SC_FORBIDDEN);

                        response.setContentType(
                            "application/json");

                        response.getWriter().write(
                            "{\"error\":\"Access denied. Insufficient permissions\"}");
                    }))

            .addFilterBefore(
                apiKeyFilter,
                BasicAuthenticationFilter.class)

            .httpBasic(Customizer.withDefaults());

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(
            PasswordEncoder passwordEncoder,

            @Value("${agentsphere.security.admin-username}")
            String username,

            @Value("${agentsphere.security.admin-password}")
            String password) {

        UserDetails admin = User.builder()
                .username(username)
                .password(passwordEncoder.encode(password))
                .roles("ADMIN")
                .build();

        return new InMemoryUserDetailsManager(admin);
    }
}