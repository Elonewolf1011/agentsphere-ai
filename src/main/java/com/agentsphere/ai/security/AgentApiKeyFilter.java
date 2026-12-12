package com.agentsphere.ai.security;

import com.agentsphere.ai.entity.Agent;
import com.agentsphere.ai.repository.AgentRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

public class AgentApiKeyFilter extends OncePerRequestFilter {

    private final ApiKeyService apiKeyService;
    private final AgentRepository agentRepository;

    public AgentApiKeyFilter(
            ApiKeyService apiKeyService,
            AgentRepository agentRepository) {

        this.apiKeyService = apiKeyService;
        this.agentRepository = agentRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String apiKey = request.getHeader("X-API-Key");

        if (apiKey == null) {
            filterChain.doFilter(request, response);
            return;
        }

        if (request.getHeader("Authorization") != null) {

            response.setStatus(
                    HttpServletResponse.SC_BAD_REQUEST);

            return;
        }

        if (!apiKey.matches("as_[A-Za-z0-9_-]{43}")) {

            unauthorized(response);
            return;
        }

        String hash = apiKeyService.hashApiKey(apiKey);

        Optional<Agent> result =
                agentRepository.findByApiKeyHashAndActiveTrue(hash);

        if (result.isEmpty()) {

            unauthorized(response);
            return;
        }

        Agent agent = result.get();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        agent.getId().toString(),
                        null,
                        List.of(
                            new SimpleGrantedAuthority("ROLE_AGENT")
                        )
                );

        SecurityContext context =
                SecurityContextHolder.createEmptyContext();

        context.setAuthentication(authentication);

        SecurityContextHolder.setContext(context);

        try {

            filterChain.doFilter(request, response);

        } finally {

            SecurityContextHolder.clearContext();
        }
    }

    private void unauthorized(
            HttpServletResponse response) throws IOException {

        SecurityContextHolder.clearContext();

        response.setStatus(
                HttpServletResponse.SC_UNAUTHORIZED);

        response.setContentType("application/json");

        response.getWriter().write(
                "{\"error\":\"Invalid or inactive agent API key\"}");
    }
}