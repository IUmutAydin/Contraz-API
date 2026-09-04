package com.founder.debateapp.exception.handler;

import com.founder.debateapp.exception.error.debate.DebateException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(1)
@RequiredArgsConstructor
public class DebateExceptionHandler {

    private final ErrorResponseFactory errorResponseFactory;

    @ExceptionHandler(DebateException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            DebateException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                exception.getErrorCode(), exception.getMessage(), request.getRequestURI());
    }
}
