package com.founder.debateapp.exception.handler;

import com.founder.debateapp.exception.error.debate.DebateException;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
@Order(1)
public class DebateExceptionHandler {

    @ExceptionHandler(DebateException.class)
    public ResponseEntity<ExceptionResponse> handleDebateException(DebateException exception) {
        return buildResponse(exception.getErrorCode(), exception.getMessage());
    }

    private ResponseEntity<ExceptionResponse> buildResponse(
            BusinessErrorCodes errorCode, String message) {
        return ResponseEntity.status(errorCode.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(message)
                        .build()
        );
    }
}
