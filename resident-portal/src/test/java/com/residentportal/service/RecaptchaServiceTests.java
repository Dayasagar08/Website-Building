package com.residentportal.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

class RecaptchaServiceTests {

    @Test
    void isConfigured_returnsFalseWhenKeysAreBlank() {
        RecaptchaService service = new RecaptchaService("", "");

        assertFalse(service.isConfigured());
        assertEquals("", service.siteKey());
    }

    @Test
    void isConfigured_returnsTrueWhenKeysArePresent() {
        RecaptchaService service = new RecaptchaService("site-key", "secret-key");

        assertTrue(service.isConfigured());
        assertEquals("site-key", service.siteKey());
    }

    @Test
    void verify_returnsTrueForFallbackCaptchaWhenNotConfigured() {
        RecaptchaService service = new RecaptchaService("", "");
        HttpServletRequest request = mock(HttpServletRequest.class);

        when(request.getParameter("captcha")).thenReturn("7");

        assertTrue(service.verify(request));
    }

    @Test
    void verify_returnsFalseWhenNoTokenAndConfigured() {
        RecaptchaService service = new RecaptchaService("site-key", "secret-key");
        HttpServletRequest request = mock(HttpServletRequest.class);

        when(request.getParameter("g-recaptcha-response")).thenReturn("");

        assertFalse(service.verify(request));
    }
}
