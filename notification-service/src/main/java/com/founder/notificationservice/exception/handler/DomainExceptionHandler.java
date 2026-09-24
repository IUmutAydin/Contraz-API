package com.founder.notificationservice.exception.handler;

import com.founder.notificationservice.exception.error.BaseException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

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
}
