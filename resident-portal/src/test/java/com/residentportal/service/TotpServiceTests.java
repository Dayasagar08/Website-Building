package com.residentportal.service;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Method;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TotpServiceTests {

    private TotpService service;

    @BeforeEach
    void setUp() {
        service = new TotpService();
    }

    @Test
    void generateSecret_returnsNonBlankBase32String() {
        String secret = service.generateSecret();

        assertNotNull(secret);
        assertFalse(secret.isBlank());
        assertTrue(secret.matches("[A-Z2-7]+"));
    }

    @Test
    void verify_rejectsInvalidInputs() {
        assertFalse(service.verify(null, "123456"));
        assertFalse(service.verify("", "123456"));
        assertFalse(service.verify("ABCDEFGH", "12345"));
        assertFalse(service.verify("ABCDEFGH", null));
        assertFalse(service.verify("ABCDEFGH", "abcdef"));
    }

    @Test
    void verify_acceptsCurrentCodeForGeneratedSecret() throws Exception {
        String secret = service.generateSecret();
        long currentCounter = Instant.now().getEpochSecond() / 30;

        Method codeMethod = TotpService.class.getDeclaredMethod("code", String.class, long.class);
        codeMethod.setAccessible(true);
        String expectedCode = (String) codeMethod.invoke(service, secret, currentCounter);

        assertTrue(expectedCode.matches("\\d{6}"));
        assertTrue(service.verify(secret, expectedCode));
    }
}
