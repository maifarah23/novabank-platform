package com.bank.onboarding.onboardingservice.shared.storage;

import com.azure.core.util.BinaryData;
import com.azure.core.util.Context;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.options.BlobParallelUploadOptions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AzureBlobDocumentStorage implements DocumentStorage {

    private final AzureStorageProperties properties;

    // Created on the first upload, not at startup.
    private volatile BlobContainerClient container;

    @Override
    public boolean isEnabled() {
        return properties.isConfigured();
    }

    @Override
    public void upload(String blobName, byte[] content, String contentType) {
        container()
                .getBlobClient(blobName)
                .uploadWithResponse(
                        new BlobParallelUploadOptions(BinaryData.fromBytes(content))
                                .setHeaders(new BlobHttpHeaders().setContentType(contentType)),
                        null,
                        Context.NONE
                );
    }

    private BlobContainerClient container() {
        if (!isEnabled()) {
            throw new IllegalStateException("Azure storage is not configured");
        }
        if (container == null) {
            synchronized (this) {
                if (container == null) {
                    BlobContainerClient client = new BlobServiceClientBuilder()
                            .connectionString(properties.connectionString())
                            .buildClient()
                            .getBlobContainerClient(properties.containerName());
                    client.createIfNotExists();   // private container
                    container = client;
                }
            }
        }
        return container;
    }
}