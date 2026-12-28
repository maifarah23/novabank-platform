package com.bank.onboarding.onboardingservice;

import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.config.ResumeEmailEncryptionProperties;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service.ResumeEmailEncryptionService;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class ResumeEmailEncryptionServiceTest {

    private ResumeEmailEncryptionService newService(byte[] keyBytes) {
        String keyBase64 = Base64.getEncoder().encodeToString(keyBytes);
        return new ResumeEmailEncryptionService(
                new ResumeEmailEncryptionProperties(keyBase64)
        );
    }

    @Test
    void encryptThenDecryptReturnsOriginalPayload() {
        var service = newService(new byte[32]);
        byte[] original = "test email payload".getBytes(StandardCharsets.UTF_8);

        byte[] encrypted = service.encrypt(original);

        assertArrayEquals(original, service.decrypt(encrypted));
    }

    @Test
    void decryptRejectsTamperedPayload() {
        var service = newService(new byte[32]);
        byte[] encrypted = service.encrypt("test".getBytes(StandardCharsets.UTF_8));
        encrypted[encrypted.length - 1] ^= 1;

        assertThrows(IllegalArgumentException.class, () -> service.decrypt(encrypted));
    }

    @Test
    void constructorRejectsKeyThatIsNot32Bytes() {
        assertThrows(
                IllegalStateException.class,
                () -> newService(new byte[16])
        );
    }
}