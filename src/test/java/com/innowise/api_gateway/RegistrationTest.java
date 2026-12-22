package com.innowise.api_gateway;

import com.github.tomakehurst.wiremock.client.BasicCredentials;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.created;
import static com.github.tomakehurst.wiremock.client.WireMock.delete;
import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.noContent;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.status;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;

class RegistrationTest extends AbstractGatewayTest {

    private static final String REQUEST = """
            {"name": "Jan", "surname": "Kowalski", "birthDate": "1990-05-20",
             "email": "jan@example.com", "login": "jan", "password": "Secret123"}
            """;
    private static final String CREATED_USER = """
            {"id": 42, "name": "Jan", "surname": "Kowalski", "birthDate": "1990-05-20",
             "email": "jan@example.com", "active": true}
            """;

    @Test
    void register_savesUserThenCredentials() {
        userServiceCreatesUser();
        SERVICES.stubFor(post("/auth/credentials").willReturn(created()));

        register(REQUEST)
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.id").isEqualTo(42)
                .jsonPath("$.email").isEqualTo("jan@example.com")
                .jsonPath("$.password").doesNotExist();

        SERVICES.verify(postRequestedFor(urlEqualTo("/internal/users"))
                .withBasicAuth(new BasicCredentials(
                        "api-gateway", INTERNAL_PASSWORD))
                .withRequestBody(equalToJson("""
                        {"name": "Jan", "surname": "Kowalski", "birthDate": "1990-05-20", "email": "jan@example.com"}
                        """)));
        SERVICES.verify(postRequestedFor(urlEqualTo("/auth/credentials"))
                .withRequestBody(equalToJson("""
                        {"userId": 42, "login": "jan", "password": "Secret123"}
                        """)));
        SERVICES.verify(0, deleteRequestedFor(anyUrl()));
    }

    @Test
    void loginIsTaken_userIsRolledBack() {
        userServiceCreatesUser();
        SERVICES.stubFor(post("/auth/credentials").willReturn(status(409)));
        SERVICES.stubFor(delete("/internal/users/42").willReturn(noContent()));

        register(REQUEST)
                .expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.detail").isEqualTo("Login is already taken");

        SERVICES.verify(1, deleteRequestedFor(urlEqualTo("/internal/users/42")));
    }

    @Test
    void authServiceFails_userIsRolledBack() {
        userServiceCreatesUser();
        SERVICES.stubFor(post("/auth/credentials")
                .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
        SERVICES.stubFor(delete("/internal/users/42").willReturn(noContent()));

        register(REQUEST)
                .expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.detail").isEqualTo("Auth Service is unavailable");

        SERVICES.verify(1, deleteRequestedFor(urlEqualTo("/internal/users/42")));
    }

    @Test
    void rollbackFailsOnce_isRetried() {
        userServiceCreatesUser();
        SERVICES.stubFor(post("/auth/credentials").willReturn(serverError()));
        SERVICES.stubFor(delete("/internal/users/42").inScenario("rollback")
                .whenScenarioStateIs(Scenario.STARTED).willReturn(serverError()).willSetStateTo("recovered"));
        SERVICES.stubFor(delete("/internal/users/42").inScenario("rollback")
                .whenScenarioStateIs("recovered").willReturn(noContent()));

        register(REQUEST).expectStatus().isEqualTo(503);

        SERVICES.verify(2, deleteRequestedFor(urlEqualTo("/internal/users/42")));
    }

    @Test
    void emailIsTaken_credentialsAreNotSaved() {
        SERVICES.stubFor(post("/internal/users").willReturn(status(409)));

        register(REQUEST)
                .expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.detail").isEqualTo("Email is already registered");

        SERVICES.verify(0, postRequestedFor(urlEqualTo("/auth/credentials")));
        SERVICES.verify(0, deleteRequestedFor(anyUrl()));
    }

    @Test
    void invalidRequest_returns400WithoutCallingServices() {
        register("""
                {"name": "", "surname": "Kowalski", "birthDate": "1990-05-20",
                 "email": "not-an-email", "login": "jan", "password": "short"}
                """)
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.errors.length()").isEqualTo(3);

        SERVICES.verify(0, anyRequestedFor(anyUrl()));
    }

    private void userServiceCreatesUser() {
        SERVICES.stubFor(post("/internal/users").willReturn(status(201)
                .withHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .withBody(CREATED_USER)));
    }

    private WebTestClient.ResponseSpec register(String body) {
        return client.post().uri("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchange();
    }
}
