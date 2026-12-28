package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service;

import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.dto.message.ResumeEmailPayload;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.Objects;

@Component
public class ResumeEmailPayloadCodec {

    private final ObjectMapper objectMapper;
    private final ResumeEmailEncryptionService encryptionService;

    public ResumeEmailPayloadCodec(
            ObjectMapper objectMapper,
            ResumeEmailEncryptionService encryptionService
    ) {
        this.objectMapper = objectMapper;
        this.encryptionService = encryptionService;
    }

    public byte[] encode(ResumeEmailPayload payload) {
        Objects.requireNonNull(payload, "Payload is required");

        try {
            byte[] json = objectMapper.writeValueAsBytes(payload);
            return encryptionService.encrypt(json);
        } catch (JacksonException exception) {
            throw new IllegalStateException(
                    "Could not serialize resume email payload",
                    exception
            );
        }
    }

    public ResumeEmailPayload decode(byte[] encryptedPayload) {
        byte[] json = encryptionService.decrypt(encryptedPayload);

        try {
            return objectMapper.readValue(json, ResumeEmailPayload.class);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException(
                    "Decrypted resume email payload is invalid",
                    exception
            );
        }
    }
}