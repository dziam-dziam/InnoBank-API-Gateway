package com.innowise.api_gateway.registration.client;

import com.innowise.api_gateway.exception.RegistrationException;
import com.innowise.api_gateway.registration.dto.SaveCredentialsRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

@Component
public class AuthServiceClient {

    private final WebClient webClient;

    public AuthServiceClient(@Qualifier("authServiceWebClient") WebClient webClient) {
        this.webClient = webClient;
    }

    public Mono<Void> saveCredentials(SaveCredentialsRequest request) {
        return webClient.post().uri("/auth/credentials")
                .bodyValue(request)
                .retrieve()
                .toBodilessEntity()
                .then()
                .onErrorMap(WebClientResponseException.Conflict.class, exception ->
                        new RegistrationException(HttpStatus.CONFLICT, "Login is already taken", exception))
                .onErrorMap(WebClientException.class, exception ->
                        new RegistrationException(HttpStatus.SERVICE_UNAVAILABLE, "Auth Service is unavailable", exception));
    }
}
