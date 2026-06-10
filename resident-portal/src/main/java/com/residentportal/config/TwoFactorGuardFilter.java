package com.residentportal.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

public class TwoFactorGuardFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        boolean pending = Boolean.TRUE.equals(request.getSession().getAttribute(
                TwoFactorAuthenticationSuccessHandler.TWO_FACTOR_PENDING));
        String path = request.getServletPath();
        boolean allowed = path.equals("/two-factor")
                || path.equals("/logout")
                || path.startsWith("/css/")
                || path.startsWith("/h2-console/");
        if (pending && !allowed) {
            response.sendRedirect("/two-factor");
            return;
        }
        filterChain.doFilter(request, response);
    }
}
