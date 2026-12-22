package com.bank.onboarding.onboardingservice.features.accountopening.service;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class AccessTokenService {

    private static final int TOKEN_BYTES = 32;   // 256 bits
    private final SecureRandom secureRandom = new SecureRandom();

    // A new random token, safe to put in a header: e.g. "kP9xQz..."
    public String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // SHA-256 of the token → 32 bytes → fits AccessTokenHash VARBINARY(32)
    public byte[] hash(String token) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    // Constant-time compare (protects against timing attacks)
    public boolean matches(String token, byte[] storedHash) {
        if (token == null || token.isBlank() || storedHash == null) {
            return false;
        }
        return MessageDigest.isEqual(hash(token), storedHash);
    }
}