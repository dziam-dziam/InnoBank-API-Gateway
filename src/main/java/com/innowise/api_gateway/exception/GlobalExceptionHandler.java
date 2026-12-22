package com.innowise.api_gateway.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.reactive.result.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.ConnectException;
import java.net.UnknownHostException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(RegistrationException.class)
    public ProblemDetail handleRegistration(RegistrationException exception) {
        log.warn("Registration failed: {}", exception.getMessage(), exception.getCause());
        return ProblemDetail.forStatusAndDetail(exception.getStatus(), exception.getMessage());
    }

    /** The service that should handle the request is not running. */
    @ExceptionHandler({ConnectException.class, UnknownHostException.class})
    public ProblemDetail handleServiceUnavailable(Exception exception) {
        log.warn("Service is unavailable", exception);
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "The service is unavailable");
    }

    @Override
    protected Mono<ResponseEntity<Object>> handleWebExchangeBindException(
            WebExchangeBindException exception, HttpHeaders headers, HttpStatusCode status, ServerWebExchange exchange
    ) {
        ProblemDetail body = exception.getBody();
        body.setProperty("errors", exception.getFieldErrors().stream()
                .map(error -> new ValidationError(error.getField(), error.getDefaultMessage()))
                .toList());
        return handleExceptionInternal(exception, body, headers, status, exchange);
    }

    private record ValidationError(String field, String message) {
    }
}
