package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service;

import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.config.ResumeEmailEncryptionProperties;
import org.springframework.stereotype.Component;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

@Component
public class ResumeEmailEncryptionService {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String KEY_ALGORITHM = "AES";
    private static final int NONCE_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final int TAG_LENGTH_BYTES = TAG_LENGTH_BITS / Byte.SIZE;

    private final SecretKeySpec key;
    private final SecureRandom secureRandom = new SecureRandom();

    public ResumeEmailEncryptionService(ResumeEmailEncryptionProperties properties) {
        byte[] keyBytes;

        try {
            keyBytes = Base64.getDecoder().decode(properties.keyBase64());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "Resume email encryption key must be valid Base64",
                    exception
            );
        }

        if (keyBytes.length != 32) {
            throw new IllegalStateException(
                    "Resume email encryption key must decode to exactly 32 bytes"
            );
        }

        this.key = new SecretKeySpec(keyBytes, KEY_ALGORITHM);
    }

    public byte[] encrypt(byte[] plaintext) {
        Objects.requireNonNull(plaintext, "Plaintext is required");

        byte[] nonce = new byte[NONCE_LENGTH_BYTES];
        secureRandom.nextBytes(nonce);

        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    key,
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce)
            );

            byte[] ciphertext = cipher.doFinal(plaintext);
            byte[] result = new byte[nonce.length + ciphertext.length];

            System.arraycopy(nonce, 0, result, 0, nonce.length);
            System.arraycopy(ciphertext, 0, result, nonce.length, ciphertext.length);

            return result;
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not encrypt resume email payload", exception);
        }
    }

    public byte[] decrypt(byte[] encryptedPayload) {
        Objects.requireNonNull(encryptedPayload, "Encrypted payload is required");

        if (encryptedPayload.length < NONCE_LENGTH_BYTES + TAG_LENGTH_BYTES) {
            throw new IllegalArgumentException("Encrypted payload is too short");
        }

        byte[] nonce = Arrays.copyOfRange(encryptedPayload, 0, NONCE_LENGTH_BYTES);
        byte[] ciphertext = Arrays.copyOfRange(
                encryptedPayload,
                NONCE_LENGTH_BYTES,
                encryptedPayload.length
        );

        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    key,
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce)
            );

            return cipher.doFinal(ciphertext);
        } catch (AEADBadTagException exception) {
            throw new IllegalArgumentException(
                    "Encrypted resume email payload failed authentication",
                    exception
            );
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not decrypt resume email payload", exception);
        }
    }
}