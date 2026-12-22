package com.bank.onboarding.onboardingservice.features.accountopening.didit.client;

import com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.request.DiditCreateSessionRequest;
import com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.response.DiditCreateSessionResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.response.DiditDecisionResponse;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.http.ResponseEntity;

import java.net.URI;

@Component
public class DiditClient {

    private final RestClient restClient;

    // For Didit's file links: no base URL and no API key (the link is already signed).
    private final RestClient downloadClient = RestClient.create();

    // A downloaded file and its type (e.g. image/jpeg).
    public record DownloadedFile(byte[] content, String contentType) {
    }

    public DiditClient(
            @Qualifier("diditRestClient") RestClient restClient) {

        this.restClient = restClient;
    }

    public DiditCreateSessionResponse createSession(
            DiditCreateSessionRequest request,
            String idempotencyKey) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Idempotency key is required"
            );
        }

        DiditCreateSessionResponse response = restClient.post()
                .uri("/v3/session/")
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(DiditCreateSessionResponse.class);

        if (response == null
                || response.sessionId() == null
                || response.url() == null) {

            throw new IllegalStateException(
                    "Didit returned an incomplete session response"
            );
        }

        return response;
    }

    // NEW: ask Didit for the current result of a session.
    public DiditDecisionResponse getDecision(String sessionId) {

        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException(
                    "Session ID is required"
            );
        }



        DiditDecisionResponse response = restClient.get()
                .uri("/v3/session/{sessionId}/decision/", sessionId)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(DiditDecisionResponse.class);

        if (response == null || response.status() == null) {
            throw new IllegalStateException(
                    "Didit returned an incomplete decision response"
            );
        }

        return response;
    }

    public DownloadedFile downloadFile(String url) {

        // URI.create keeps the signed link exactly as Didit sent it.
        ResponseEntity<byte[]> response = downloadClient.get()
                .uri(URI.create(url))
                .retrieve()
                .toEntity(byte[].class);

        byte[] body = response.getBody();

        if (body == null || body.length == 0) {
            throw new IllegalStateException("Didit returned an empty file");
        }

        MediaType type = response.getHeaders().getContentType();

        return new DownloadedFile(
                body,
                type != null ? type.toString() : MediaType.IMAGE_JPEG_VALUE
        );
    }
}