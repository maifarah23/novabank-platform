package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service;

import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.config.OtpProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class OtpCodeService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final SecureRandom secureRandom = new SecureRandom();
    private final OtpProperties otpProperties;

    public String generateCode() {
        int length = otpProperties.length();
        int bound = (int) Math.pow(10, length);           // 6 → 1,000,000
        int number = secureRandom.nextInt(bound);          // 0 .. 999,999
        return String.format("%0" + length + "d", number);
    }

    public byte[] hash(String code, UUID journeyKey){
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(
                    new SecretKeySpec(
                            otpProperties.hmacSecret().getBytes(StandardCharsets.UTF_8),
                            (HMAC_ALGORITHM)
                    )
            );
            return mac.doFinal((journeyKey + ":" + code).getBytes(StandardCharsets.UTF_8));

        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
    }

    // Constant-time compare (same idea as AccessTokenService.matches)
    public boolean matches(String code, UUID journeyKey, byte[] storedHash) {
        if (code == null || code.isBlank() || journeyKey == null || storedHash == null) {
            return false;
        }
        return MessageDigest.isEqual(hash(code, journeyKey), storedHash);
    }
}