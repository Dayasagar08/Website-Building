package com.residentportal.service;

import com.residentportal.model.AppUser;
import com.residentportal.model.PasswordResetToken;
import com.residentportal.repository.PasswordResetTokenRepository;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetService {
    private final PasswordResetTokenRepository tokenRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public PasswordResetService(PasswordResetTokenRepository tokenRepository) {
        this.tokenRepository = tokenRepository;
    }

    public PasswordResetToken createToken(AppUser user) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);

        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setToken(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
        resetToken.setExpiresAt(LocalDateTime.now().plusMinutes(30));
        return tokenRepository.save(resetToken);
    }

    public Optional<PasswordResetToken> validToken(String token) {
        return tokenRepository.findByToken(token)
                .filter(resetToken -> resetToken.getUsedAt() == null)
                .filter(resetToken -> resetToken.getExpiresAt().isAfter(LocalDateTime.now()));
    }

    public void markUsed(PasswordResetToken token) {
        token.setUsedAt(LocalDateTime.now());
        tokenRepository.save(token);
    }
}
