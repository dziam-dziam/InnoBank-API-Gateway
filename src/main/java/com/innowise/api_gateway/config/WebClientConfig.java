package com.innowise.api_gateway.config;

import io.netty.channel.ChannelOption;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;

@Configuration
public class WebClientConfig {

    @Bean
    public WebClient userServiceWebClient(
            @Value("${services.users.url}") String url,
            @Value("${services.users.password}") String password
    ) {
        if (password.isBlank()) {
            throw new IllegalArgumentException("Configure a password for User Service");
        }
        return webClient(url)
                .defaultHeaders(headers -> headers.setBasicAuth("api-gateway", password))
                .build();
    }

    @Bean
    public WebClient authServiceWebClient(@Value("${services.auth.url}") String url) {
        return webClient(url).build();
    }

    private static WebClient.Builder webClient(String url) {
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 2000)
                .responseTimeout(Duration.ofSeconds(15));
        return WebClient.builder().baseUrl(url).clientConnector(new ReactorClientHttpConnector(httpClient));
    }
}
