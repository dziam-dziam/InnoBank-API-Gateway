package com.innowise.api_gateway.registration;

import com.innowise.api_gateway.registration.client.AuthServiceClient;
import com.innowise.api_gateway.registration.client.UserServiceClient;
import com.innowise.api_gateway.registration.dto.CreateUserRequest;
import com.innowise.api_gateway.registration.dto.RegisterRequest;
import com.innowise.api_gateway.registration.dto.SaveCredentialsRequest;
import com.innowise.api_gateway.registration.dto.UserResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;


@Slf4j
@Service
@RequiredArgsConstructor
public class RegistrationService {

    private final UserServiceClient userServiceClient;
    private final AuthServiceClient authServiceClient;

    public Mono<UserResponse> register(RegisterRequest request) {
        Mono<UserResponse> registration = userServiceClient
                .createUser(new CreateUserRequest(
                        request.name(), request.surname(), request.birthDate(), request.email()))
                .flatMap(user -> authServiceClient
                        .saveCredentials(new SaveCredentialsRequest(user.id(), request.login(), request.password()))
                        .thenReturn(user)
                        .onErrorResume(exception -> rollbackUser(user.id()).then(Mono.error(exception))));

        // A client that disconnects cancels its request. Registration still has to finish or roll back.
        return Mono.defer(() -> Mono.fromFuture(registration.toFuture(), true));
    }

    private Mono<Void> rollbackUser(Long userId) {
        return userServiceClient.deleteUser(userId)
                .retryWhen(Retry.backoff(3, Duration.ofMillis(200)))
                .doOnSuccess(ignored -> log.info("Rolled back registration of user {}", userId))
                .onErrorResume(exception -> {
                    log.error("Rollback failed, delete user {} manually", userId, exception);
                    return Mono.empty();
                });
    }
}
