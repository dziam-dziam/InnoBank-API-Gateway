package com.innowise.api_gateway.registration.dto;

import java.time.LocalDate;

public record UserResponse(Long id, String name, String surname, LocalDate birthDate, String email, Boolean active) {
}
