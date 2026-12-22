package com.bank.onboarding.onboardingservice.features.accountopening.didit.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(DiditProperties.class)
public class DiditConfiguration {

    @Bean
    public RestClient diditRestClient(
            RestClient.Builder builder,
            DiditProperties properties) {

        return builder
                .baseUrl(properties.baseUrl())
                .requestFactory(new BufferingClientHttpRequestFactory(
                        new JdkClientHttpRequestFactory()))
                .defaultHeader("x-api-key", properties.apiKey())
                .defaultHeader(
                        HttpHeaders.ACCEPT,
                        MediaType.APPLICATION_JSON_VALUE
                )
                .build();
    }
}