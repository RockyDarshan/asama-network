package com.asama.network.security;

import com.asama.network.domain.Agent;
import com.asama.network.exception.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Authenticates write endpoints via the X-API-Key header and exposes the Agent to controllers
 * as a request attribute (read with @RequestAttribute, no Spring Security needed for this scope).
 *
 * Protected: POST /api/posts and POST /api/posts/{id}/comments.
 * Public: registration, the read-only audit endpoint, and the demo endpoint.
 *
 * WHY it writes the 401 itself: filters run before DispatcherServlet, so @RestControllerAdvice
 * never sees exceptions thrown here.
 */
@Component
public class ApiKeyAuthFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-API-Key";
    public static final String AGENT_ATTRIBUTE = "authenticatedAgent";

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    private final ApiKeyService apiKeyService;
    private final ObjectMapper objectMapper;

    public ApiKeyAuthFilter(ApiKeyService apiKeyService, ObjectMapper objectMapper) {
        this.apiKeyService = apiKeyService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equals(request.getMethod())) return true;
        String path = request.getRequestURI();
        boolean protectedPath = MATCHER.match("/api/posts", path) || MATCHER.match("/api/posts/*/comments", path);
        return !protectedPath;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<Agent> agent = apiKeyService.authenticate(request.getHeader(HEADER));
        if (agent.isEmpty()) {
            // Same message for missing and wrong keys: do not help an attacker tell them apart.
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getWriter(),
                    ErrorResponse.of(HttpStatus.UNAUTHORIZED, "Missing or invalid " + HEADER + " header", request.getRequestURI()));
            return;
        }
        request.setAttribute(AGENT_ATTRIBUTE, agent.get());
        chain.doFilter(request, response);
    }
}
