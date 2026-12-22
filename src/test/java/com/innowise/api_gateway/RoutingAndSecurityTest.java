package com.innowise.api_gateway;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.util.stream.Stream;

import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

class RoutingAndSecurityTest extends AbstractGatewayTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "/user/get/1", "/paymentCard/get/1", "/api/me", "/api/me/cards",
            "/api/orders", "/api/orders/1", "/api/items"
    })
    void validToken_requestIsForwardedWithTheSameToken(String path) {
        SERVICES.stubFor(any(urlEqualTo(path + "?page=2")).willReturn(okJson("{\"ok\":true}")));
        String token = accessToken();

        client.get().uri(path + "?page=2").header(HttpHeaders.AUTHORIZATION, token).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.ok").isEqualTo(true);

        SERVICES.verify(1, getRequestedFor(urlEqualTo(path + "?page=2"))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo(token)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/user/get/1", "/api/me", "/api/orders", "/api/payments/me", "/auth/validate", "/unknown"})
    void withoutToken_requestIsRejectedAndNotForwarded(String path) {
        client.get().uri(path).exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);

        SERVICES.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void wrongTokens_areRejected() {
        Stream.of(refreshToken(), expiredToken(), tokenSignedWithUnknownKey(), "Bearer abc").forEach(token ->
                client.get().uri("/api/orders").header(HttpHeaders.AUTHORIZATION, token).exchange()
                        .expectStatus().isUnauthorized());

        SERVICES.verify(0, anyRequestedFor(urlEqualTo("/api/orders")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/auth/login", "/auth/refresh"})
    void loginAndRefresh_workWithoutToken(String path) {
        SERVICES.stubFor(post(path).willReturn(okJson("{\"accessToken\":\"a\"}")));

        client.post().uri(path).contentType(MediaType.APPLICATION_JSON).bodyValue("{}").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.accessToken").isEqualTo("a");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/internal/users/1", "/auth/credentials"})
    void internalEndpoints_areNotReachableEvenWithToken(String path) {
        client.post().uri(path).header(HttpHeaders.AUTHORIZATION, accessToken()).exchange()
                .expectStatus().isNotFound();

        SERVICES.verify(0, anyRequestedFor(urlPathMatching("/internal/.*|/auth/.*")));
    }

    @Test
    void publicKeyCannotBeFetched_returns503() {
        SERVICES.stubFor(get("/.well-known/jwks.json").willReturn(serverError()));

        client.get().uri("/api/orders").header(HttpHeaders.AUTHORIZATION, tokenWithNewKeyId()).exchange()
                .expectStatus().isEqualTo(503);
    }

    @Test
    void serviceIsDown_returns503() {
        client.get().uri("/api/payments/me").header(HttpHeaders.AUTHORIZATION, accessToken()).exchange()
                .expectStatus().isEqualTo(503);
    }
}
