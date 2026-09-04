package com.founder.fileservice.exception.handler;

import com.founder.fileservice.exception.error.FileException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(1)
@RequiredArgsConstructor
public class FileExceptionHandler {

    private final ErrorResponseFactory errorResponseFactory;

    @ExceptionHandler(FileException.class)
    public ResponseEntity<ExceptionResponse> handleException(
        FileException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                exception.getErrorCode(), exception.getMessage(), request.getRequestURI());
    }
}
