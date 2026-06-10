package com.residentportal.controller;

import com.residentportal.config.TwoFactorAuthenticationSuccessHandler;
import com.residentportal.model.AppUser;
import com.residentportal.model.PasswordResetToken;
import com.residentportal.repository.AppUserRepository;
import com.residentportal.service.PasswordResetService;
import com.residentportal.service.TotpService;
import java.security.Principal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.servlet.http.HttpSession;

@Controller
public class SecurityAccountController {
    private final AppUserRepository userRepository;
    private final PasswordResetService passwordResetService;
    private final PasswordEncoder passwordEncoder;
    private final TotpService totpService;

    public SecurityAccountController(
            AppUserRepository userRepository,
            PasswordResetService passwordResetService,
            PasswordEncoder passwordEncoder,
            TotpService totpService) {
        this.userRepository = userRepository;
        this.passwordResetService = passwordResetService;
        this.passwordEncoder = passwordEncoder;
        this.totpService = totpService;
    }

    @GetMapping("/forgot-password")
    String forgotPassword() {
        return "forgot-password";
    }

    @PostMapping("/forgot-password")
    String requestPasswordReset(@RequestParam String usernameOrEmail, RedirectAttributes redirectAttributes) {
        userRepository.findByUsername(usernameOrEmail)
                .or(() -> userRepository.findByPersonalEmail(usernameOrEmail))
                .ifPresent(user -> {
                    PasswordResetToken token = passwordResetService.createToken(user);
                    redirectAttributes.addFlashAttribute("resetLink", "/reset-password?token=" + token.getToken());
                });
        redirectAttributes.addFlashAttribute("message", "If the account exists, a password reset link has been generated.");
        return "redirect:/forgot-password";
    }

    @GetMapping("/reset-password")
    String resetPassword(@RequestParam String token, Model model) {
        if (passwordResetService.validToken(token).isEmpty()) {
            model.addAttribute("error", "This reset link is invalid or expired.");
        }
        model.addAttribute("token", token);
        return "reset-password";
    }

    @PostMapping("/reset-password")
    String submitPasswordReset(
            @RequestParam String token,
            @RequestParam String password,
            RedirectAttributes redirectAttributes,
            Model model) {
        if (password == null || password.length() < 8) {
            model.addAttribute("token", token);
            model.addAttribute("error", "Password must be at least 8 characters.");
            return "reset-password";
        }

        return passwordResetService.validToken(token)
                .map(resetToken -> {
                    AppUser user = resetToken.getUser();
                    user.setPassword(passwordEncoder.encode(password));
                    userRepository.save(user);
                    passwordResetService.markUsed(resetToken);
                    redirectAttributes.addFlashAttribute("message", "Password updated. Please login.");
                    return "redirect:/login";
                })
                .orElseGet(() -> {
                    model.addAttribute("token", token);
                    model.addAttribute("error", "This reset link is invalid or expired.");
                    return "reset-password";
                });
    }

    @GetMapping("/two-factor")
    String twoFactor() {
        return "two-factor";
    }

    @PostMapping("/two-factor")
    String verifyTwoFactor(
            Principal principal,
            HttpSession session,
            @RequestParam String code,
            RedirectAttributes redirectAttributes) {
        AppUser user = userRepository.findByUsername(principal.getName()).orElseThrow();
        if (!totpService.verify(user.getTwoFactorSecret(), code)) {
            redirectAttributes.addFlashAttribute("error", "Invalid authentication code.");
            return "redirect:/two-factor";
        }
        session.removeAttribute(TwoFactorAuthenticationSuccessHandler.TWO_FACTOR_PENDING);
        return "redirect:/dashboard";
    }

    @GetMapping("/account/security")
    String accountSecurity(Principal principal, Model model) {
        AppUser user = userRepository.findByUsername(principal.getName()).orElseThrow();
        if (user.getTwoFactorSecret() == null || user.getTwoFactorSecret().isBlank()) {
            user.setTwoFactorSecret(totpService.generateSecret());
            userRepository.save(user);
        }
        model.addAttribute("user", user);
        return "account-security";
    }

    @PostMapping("/account/security/2fa/enable")
    String enableTwoFactor(
            Principal principal,
            @RequestParam String code,
            RedirectAttributes redirectAttributes) {
        AppUser user = userRepository.findByUsername(principal.getName()).orElseThrow();
        if (!totpService.verify(user.getTwoFactorSecret(), code)) {
            redirectAttributes.addFlashAttribute("error", "Invalid code. Scan or enter the secret and try again.");
            return "redirect:/account/security";
        }
        user.setTwoFactorEnabled(true);
        userRepository.save(user);
        redirectAttributes.addFlashAttribute("message", "Two-factor authentication is enabled.");
        return "redirect:/account/security";
    }

    @PostMapping("/account/security/2fa/disable")
    String disableTwoFactor(Principal principal, RedirectAttributes redirectAttributes) {
        AppUser user = userRepository.findByUsername(principal.getName()).orElseThrow();
        user.setTwoFactorEnabled(false);
        user.setTwoFactorSecret(totpService.generateSecret());
        userRepository.save(user);
        redirectAttributes.addFlashAttribute("message", "Two-factor authentication is disabled.");
        return "redirect:/account/security";
    }
}
