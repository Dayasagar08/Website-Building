package com.residentportal.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.residentportal.service.RecaptchaService;
import java.io.IOException;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

public class CaptchaFilter extends OncePerRequestFilter {
    private final RecaptchaService recaptchaService;

    public CaptchaFilter(RecaptchaService recaptchaService) {
        this.recaptchaService = recaptchaService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if ("POST".equalsIgnoreCase(request.getMethod()) && "/login".equals(request.getServletPath())) {
            if (!recaptchaService.verify(request)) {
                response.sendRedirect("/login?captcha");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    public static Class<UsernamePasswordAuthenticationFilter> beforeLoginFilter() {
        return UsernamePasswordAuthenticationFilter.class;
    }
}
