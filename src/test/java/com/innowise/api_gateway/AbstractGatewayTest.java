package com.innowise.api_gateway;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

/** Starts the whole gateway. WireMock stands in for the services behind it, except Payment Service, which is down. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class AbstractGatewayTest {

    protected static final String INTERNAL_PASSWORD = "test-gateway-password";
    protected static final WireMockServer SERVICES = new WireMockServer(options().dynamicPort());
    private static final RSAKey SIGNING_KEY = generateKey("test-key");

    static {
        SERVICES.start();
    }

    @LocalServerPort
    private int port;

    protected WebTestClient client;

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        registry.add("services.auth.url", SERVICES::baseUrl);
        registry.add("services.users.url", SERVICES::baseUrl);
        registry.add("services.users.password", () -> INTERNAL_PASSWORD);
        registry.add("services.orders.url", SERVICES::baseUrl);
        registry.add("services.payments.url", () -> "http://localhost:1");
    }

    @BeforeEach
    void resetServices() {
        client = WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .responseTimeout(Duration.ofSeconds(15))
                .build();
        SERVICES.resetAll();
        SERVICES.stubFor(get("/.well-known/jwks.json")
                .willReturn(okJson(new JWKSet(SIGNING_KEY.toPublicJWK()).toString())));
    }

    protected static String accessToken() {
        return bearer("access", Instant.now().plusSeconds(300), SIGNING_KEY);
    }

    protected static String refreshToken() {
        return bearer("refresh", Instant.now().plusSeconds(300), SIGNING_KEY);
    }

    protected static String expiredToken() {
        return bearer("access", Instant.now().minusSeconds(300), SIGNING_KEY);
    }

    protected static String tokenSignedWithUnknownKey() {
        return bearer("access", Instant.now().plusSeconds(300), generateKey("test-key"));
    }

    protected static String tokenWithNewKeyId() {
        return bearer("access", Instant.now().plusSeconds(300), generateKey("new-key"));
    }

    private static String bearer(String type, Instant expiration, RSAKey key) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("7")
                .claim("role", "USER")
                .claim("type", type)
                .expirationTime(Date.from(expiration))
                .build();
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        try {
            jwt.sign(new RSASSASigner(key));
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
        return "Bearer " + jwt.serialize();
    }

    private static RSAKey generateKey(String keyId) {
        try {
            return new RSAKeyGenerator(2048).keyID(keyId).generate();
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
