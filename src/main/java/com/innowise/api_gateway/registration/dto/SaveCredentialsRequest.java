package com.innowise.api_gateway.registration.dto;

public record SaveCredentialsRequest(Long userId, String login, String password) {
}
