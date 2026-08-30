package com.founder.notificationservice.exception.handler;

import com.founder.notificationservice.exception.error.notification.NotificationException;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
@Order(1)
public class NotificationExceptionHandler {

    @ExceptionHandler(NotificationException.class)
    public ResponseEntity<ExceptionResponse> handleNotificationException(NotificationException exception) {
        var errorCode = exception.getErrorCode();
        return ResponseEntity.status(errorCode.getHttpStatus()).body(ExceptionResponse.builder()
                .timestamp(Instant.now())
                .businessErrorCode(errorCode.getCode())
                .businessErrorDescription(errorCode.getDescription())
                .error(errorCode.name())
                .description(exception.getMessage())
                .build());
    }
}
