package com.residentportal.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Service
public class RecaptchaService {
    private final String siteKey;
    private final String secretKey;
    private final RestClient restClient = RestClient.create();

    public RecaptchaService(
            @Value("${portal.recaptcha.site-key:}") String siteKey,
            @Value("${portal.recaptcha.secret-key:}") String secretKey) {
        this.siteKey = siteKey;
        this.secretKey = secretKey;
    }

    public boolean isConfigured() {
        return !siteKey.isBlank() && !secretKey.isBlank();
    }

    public String siteKey() {
        return siteKey;
    }

    public boolean verify(HttpServletRequest request) {
        if (!isConfigured()) {
            return "7".equals(request.getParameter("captcha"));
        }

        String token = request.getParameter("g-recaptcha-response");
        if (token == null || token.isBlank()) {
            return false;
        }

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("secret", secretKey);
        body.add("response", token);
        body.add("remoteip", request.getRemoteAddr());

        try {
            RecaptchaResponse response = restClient.post()
                    .uri("https://www.google.com/recaptcha/api/siteverify")
                    .body(body)
                    .retrieve()
                    .body(RecaptchaResponse.class);
            return response != null && response.success();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public record RecaptchaResponse(boolean success) {
    }
}
