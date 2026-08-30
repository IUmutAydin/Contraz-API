package com.founder.fileservice.exception.handler;

import com.founder.fileservice.exception.error.FileException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
@Order(1)
public class FileExceptionHandler {

    @ExceptionHandler(FileException.class)
    public ResponseEntity<ExceptionResponse> handleFileException(
            FileException exception, HttpServletRequest request) {
        var errorCode = exception.getErrorCode();
        return ResponseEntity.status(errorCode.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .status(errorCode.getHttpStatus().value())
                        .error(errorCode.getHttpStatus().getReasonPhrase())
                        .code(String.valueOf(errorCode.getCode()))
                        .message(exception.getMessage())
                        .path(request.getRequestURI())
                        .build()
        );
    }
}
