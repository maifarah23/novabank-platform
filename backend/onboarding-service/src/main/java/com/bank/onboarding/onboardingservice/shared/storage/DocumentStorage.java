package com.bank.onboarding.onboardingservice.shared.storage;

public interface  DocumentStorage {
    boolean isEnabled();
    void upload(String blobName, byte[] content, String contentType);
}
