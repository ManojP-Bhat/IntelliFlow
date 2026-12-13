package com.intelliflow.config;

import com.intelliflow.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Reads "Authorization: Bearer <token>".
 *  - Valid token      -> the request is treated as "logged in".
 *  - No token         -> the request simply continues as anonymous (Spring Security decides what is allowed).
 *  - INVALID token    -> 401. The browser sent a token, so it believes the user is logged in; pretending the user
 *                        is anonymous would make public endpoints (like POST /api/reviews/analyze) succeed WITHOUT
 *                        saving anything, and the user would never find out. A 401 lets the frontend clear the dead
 *                        session and ask the user to log in again.
 *
 * A token is invalid when it has expired, was signed with a different JWT_SECRET, or belongs to a user id that
 * does not exist in the database the backend is currently connected to (e.g. DB dropped / MySQL <-> H2 switched).
 */
public class TokenAuthFilter extends OncePerRequestFilter {

    private final TokenService tokenService;
    private final UserRepository userRepository;

    public TokenAuthFilter(TokenService tokenService, UserRepository userRepository) {
        this.tokenService = tokenService;
        this.userRepository = userRepository;
    }

    /** Login / register must keep working even if the browser still holds an old, dead token. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "/api/auth/login".equals(path) || "/api/auth/register".equals(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            Long userId = tokenService.validate(header.substring(7).trim());
            if (userId != null && userRepository.existsById(userId)) {
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        userId, null, List.of(new SimpleGrantedAuthority("ROLE_STUDENT")));
                SecurityContextHolder.getContext().setAuthentication(auth);
            } else {
                SecurityContextHolder.clearContext();
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                response.getWriter().write(
                        "{\"success\":false,\"message\":\"Your session has expired. Please log in again.\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
