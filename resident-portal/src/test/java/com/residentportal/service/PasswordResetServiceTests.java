package com.residentportal.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.residentportal.model.AppUser;
import com.residentportal.model.PasswordResetToken;
import com.residentportal.repository.PasswordResetTokenRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PasswordResetServiceTests {

    private PasswordResetTokenRepository repository;
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        repository = mock(PasswordResetTokenRepository.class);
        service = new PasswordResetService(repository);
    }

    @Test
    void createToken_generatesTokenWithExpirationAndUser() {
        when(repository.save(any(PasswordResetToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AppUser user = new AppUser();
        PasswordResetToken token = service.createToken(user);

        assertNotNull(token);
        assertNotNull(token.getToken());
        assertFalse(token.getToken().isBlank());
        assertNotNull(token.getExpiresAt());
        assertTrue(token.getExpiresAt().isAfter(LocalDateTime.now()));
        assertSame(user, token.getUser());
    }

    @Test
    void validToken_returnsTokenWhenUnusedAndNotExpired() {
        PasswordResetToken token = new PasswordResetToken();
        token.setToken("valid-token");
        token.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        token.setUsedAt(null);

        when(repository.findByToken("valid-token")).thenReturn(Optional.of(token));

        Optional<PasswordResetToken> result = service.validToken("valid-token");

        assertTrue(result.isPresent());
        assertSame(token, result.get());
    }

    @Test
    void validToken_returnsEmptyWhenExpired() {
        PasswordResetToken token = new PasswordResetToken();
        token.setToken("expired-token");
        token.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        token.setUsedAt(null);

        when(repository.findByToken("expired-token")).thenReturn(Optional.of(token));

        assertTrue(service.validToken("expired-token").isEmpty());
    }

    @Test
    void validToken_returnsEmptyWhenAlreadyUsed() {
        PasswordResetToken token = new PasswordResetToken();
        token.setToken("used-token");
        token.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        token.setUsedAt(LocalDateTime.now().minusMinutes(1));

        when(repository.findByToken("used-token")).thenReturn(Optional.of(token));

        assertTrue(service.validToken("used-token").isEmpty());
    }

    @Test
    void markUsed_setsUsedAtAndSavesToken() {
        PasswordResetToken token = new PasswordResetToken();
        token.setToken("mark-used-token");
        token.setUsedAt(null);

        when(repository.save(any(PasswordResetToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.markUsed(token);

        assertNotNull(token.getUsedAt());
        verify(repository).save(token);
    }
}
