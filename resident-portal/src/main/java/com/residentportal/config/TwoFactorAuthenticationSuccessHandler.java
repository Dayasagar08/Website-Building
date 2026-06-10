package com.residentportal.config;

import com.residentportal.repository.AppUserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
public class TwoFactorAuthenticationSuccessHandler implements AuthenticationSuccessHandler {
    public static final String TWO_FACTOR_PENDING = "TWO_FACTOR_PENDING";

    private final AppUserRepository userRepository;

    public TwoFactorAuthenticationSuccessHandler(AppUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        userRepository.findByUsername(authentication.getName()).ifPresent(user -> {
            if (user.isTwoFactorEnabled()) {
                request.getSession().setAttribute(TWO_FACTOR_PENDING, true);
            }
        });
        if (Boolean.TRUE.equals(request.getSession().getAttribute(TWO_FACTOR_PENDING))) {
            response.sendRedirect("/two-factor");
        } else {
            response.sendRedirect("/dashboard");
        }
    }
}
