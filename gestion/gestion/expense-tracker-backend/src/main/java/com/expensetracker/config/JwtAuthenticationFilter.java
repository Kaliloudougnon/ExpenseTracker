package com.expensetracker.config;

import com.expensetracker.entities.AccountUser;
import com.expensetracker.repository.AccountUserRepository;
import com.expensetracker.services.JwtTokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtTokenService tokens;
    private final AccountUserRepository users;

    public JwtAuthenticationFilter(JwtTokenService tokens, AccountUserRepository users) {
        this.tokens = tokens;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        String token = authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)
                ? authorization.substring(7) : null;
        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            tokens.subject(token)
                    .flatMap(users::findByEmail)
                    .filter(AccountUser::isEnabled)
                    .ifPresent(user -> SecurityContextHolder.getContext().setAuthentication(
                            UsernamePasswordAuthenticationToken.authenticated(
                                    user.getUsername(), null, user.getAuthorities())));
        }
        filterChain.doFilter(request, response);
    }
}
