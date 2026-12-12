package com.agentsphere.ai.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AgentAuthorizationService {

    private Authentication getAuthentication() {

        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {

            throw new AccessDeniedException(
                    "Authentication required");
        }

        return authentication;
    }

    public boolean isAdmin() {

        Authentication authentication =
                getAuthentication();

        return authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority()
                                .equals("ROLE_ADMIN"));
    }

    public void requireAdmin() {

        if (!isAdmin()) {

            throw new AccessDeniedException(
                    "Administrator access required");
        }
    }

    public UUID getAuthenticatedAgentId() {

        Authentication authentication =
                getAuthentication();

        boolean isAgent = authentication
                .getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority()
                                .equals("ROLE_AGENT"));

        if (!isAgent) {

            throw new AccessDeniedException(
                    "Agent authentication required");
        }

        try {

            return UUID.fromString(
                    authentication.getName());

        } catch (IllegalArgumentException exception) {

            throw new AccessDeniedException(
                    "Invalid authenticated agent identity");
        }
    }

    public void requireOwnership(UUID ownerAgentId) {

        if (isAdmin()) {
            return;
        }

        UUID authenticatedAgentId =
                getAuthenticatedAgentId();

        if (ownerAgentId == null
                || !authenticatedAgentId.equals(ownerAgentId)) {

            throw new AccessDeniedException(
                    "You cannot access or modify "
                    + "another agent's resources");
        }
    }
}