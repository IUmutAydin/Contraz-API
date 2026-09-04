package com.founder.notificationservice.exception.handler;

import com.founder.notificationservice.exception.error.notification.NotificationException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(1)
@RequiredArgsConstructor
public class NotificationExceptionHandler {

    private final ErrorResponseFactory errorResponseFactory;

    @ExceptionHandler(NotificationException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            NotificationException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                exception.getErrorCode(), exception.getMessage(), request.getRequestURI());
    }
}
