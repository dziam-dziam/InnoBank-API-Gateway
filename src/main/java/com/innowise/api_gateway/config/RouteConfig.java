package com.innowise.api_gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


@Configuration
public class RouteConfig {

    @Bean
    public RouteLocator routes(
            RouteLocatorBuilder builder,
            @Value("${services.auth.url}") String authUrl,
            @Value("${services.users.url}") String usersUrl,
            @Value("${services.orders.url}") String ordersUrl,
            @Value("${services.payments.url}") String paymentsUrl
    ) {
        return builder.routes()
                .route("auth-service", route -> route
                        .path("/auth/login", "/auth/refresh", "/auth/validate")
                        .filters(filters -> filters.preserveHostHeader())
                        .uri(authUrl))
                .route("user-service", route -> route
                        .path("/user/**", "/paymentCard/**", "/api/me", "/api/me/**")
                        .filters(filters -> filters.preserveHostHeader())
                        .uri(usersUrl))
                .route("order-service", route -> route
                        .path("/api/orders/**", "/api/items/**")
                        .filters(filters -> filters.preserveHostHeader())
                        .uri(ordersUrl))
                .route("payment-service", route -> route
                        .path("/api/payments/**")
                        .filters(filters -> filters.preserveHostHeader())
                        .uri(paymentsUrl))
                .build();
    }
}
