package com.innowise.api_gateway.registration.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record RegisterRequest(
        @NotBlank @Size(max = 30) String name,
        @NotBlank @Size(max = 30) String surname,
        @NotNull @PastOrPresent LocalDate birthDate,
        @NotBlank @Email String email,
        @NotBlank @Size(min = 3, max = 50) String login,
        // BCrypt, used by Auth Service, accepts at most 72 bytes
        @NotBlank @Size(min = 8, max = 72) String password
) {
    /** Keeps the password out of logs. */
    @Override
    public String toString() {
        return "RegisterRequest[login=" + login + "]";
    }
}
