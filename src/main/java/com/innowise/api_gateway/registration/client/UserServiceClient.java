package com.innowise.api_gateway.registration.client;

import com.innowise.api_gateway.exception.RegistrationException;
import com.innowise.api_gateway.registration.dto.CreateUserRequest;
import com.innowise.api_gateway.registration.dto.UserResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

@Component
public class UserServiceClient {

    private final WebClient webClient;

    public UserServiceClient(@Qualifier("userServiceWebClient") WebClient webClient) {
        this.webClient = webClient;
    }

    public Mono<UserResponse> createUser(CreateUserRequest request) {
        return webClient.post().uri("/internal/users")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(UserResponse.class)
                .onErrorMap(WebClientResponseException.Conflict.class, exception ->
                        new RegistrationException(HttpStatus.CONFLICT, "Email is already registered", exception))
                .onErrorMap(WebClientException.class, exception ->
                        new RegistrationException(HttpStatus.SERVICE_UNAVAILABLE, "User Service is unavailable", exception));
    }

    public Mono<Void> deleteUser(Long id) {
        return webClient.delete().uri("/internal/users/{id}", id)
                .retrieve()
                .toBodilessEntity()
                .then();
    }
}
