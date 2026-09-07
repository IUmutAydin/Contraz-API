package com.founder.gateway.error;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.TOO_MANY_REQUESTS;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

public enum GatewayErrorCodes {

    AUTHENTICATION_REQUIRED(700, UNAUTHORIZED, "Authentication is required"),
    INVALID_TOKEN(701, UNAUTHORIZED, "Access token is invalid or expired"),
    RATE_LIMIT_EXCEEDED(710, TOO_MANY_REQUESTS, "Too many requests"),
    ;

    @Getter
    private final int code;
    @Getter
    private final HttpStatus httpStatus;
    @Getter
    private final String message;

    GatewayErrorCodes(int code, HttpStatus httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }
}
