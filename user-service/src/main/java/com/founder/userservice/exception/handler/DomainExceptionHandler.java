package com.founder.userservice.exception.handler;

import com.founder.userservice.exception.error.BaseException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.*;

@RestControllerAdvice
@Order(1)
@RequiredArgsConstructor
public class DomainExceptionHandler {

    private final ErrorResponseFactory errorResponseFactory;

    @ExceptionHandler(BaseException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            BaseException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                exception.getErrorCode(), request.getRequestURI());
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ExceptionResponse> handleBadCredentials(
            BadCredentialsException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                BAD_CREDENTIALS, request.getRequestURI());
    }

    @ExceptionHandler(UsernameNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleUsernameNotFound(
            UsernameNotFoundException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                BAD_CREDENTIALS, request.getRequestURI());
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ExceptionResponse> handleDisabled(
            DisabledException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                ACCOUNT_DISABLED, request.getRequestURI());
    }

    @ExceptionHandler(LockedException.class)
    public ResponseEntity<ExceptionResponse> handleLocked(
            LockedException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                ACCOUNT_LOCKED, request.getRequestURI());
    }
}
