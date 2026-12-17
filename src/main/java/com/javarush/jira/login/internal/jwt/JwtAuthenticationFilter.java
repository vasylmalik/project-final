package com.javarush.jira.login.internal.jwt;

import com.javarush.jira.login.AuthUser;
import com.javarush.jira.login.User;
import com.javarush.jira.login.internal.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final boolean allowCookie;
    private final AuthenticationEntryPoint entryPoint;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        boolean bearer = header != null
                && header.regionMatches(true, 0, "Bearer ", 0, 7);

        String token = bearer
                ? header.substring(7).trim()
                : allowCookie
                ? getCookieToken(request)
                : null;

        if (token != null) {
            try {
                long userId = jwtService.validateToken(token, bearer);

                User user = userRepository.findById(userId)
                        .filter(User::isEnabled)
                        .orElseThrow(() ->
                                new BadCredentialsException("Invalid user"));

                AuthUser authUser = new AuthUser(user);

                var authentication =
                        UsernamePasswordAuthenticationToken.authenticated(
                                authUser,
                                null,
                                authUser.getAuthorities()
                        );

                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);

            } catch (JwtException | IllegalArgumentException
                     | BadCredentialsException ex) {

                SecurityContextHolder.clearContext();

                if (bearer) {
                    entryPoint.commence(
                            request,
                            response,
                            new BadCredentialsException("Invalid JWT")
                    );
                    return;
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private String getCookieToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();

        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("JWT_TOKEN".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }

        return null;
    }
}