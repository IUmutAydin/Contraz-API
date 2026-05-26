package com.founder.fileservice.exception.handler;

import com.founder.fileservice.exception.error.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
@Order(1)
public class FileExceptionHandler {

    
    @ExceptionHandler(FileNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            FileNotFoundException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.NOT_FOUND, "FILE_NOT_FOUND", ex.getMessage(), request);
    }

    
    @ExceptionHandler(FileTooLargeException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            FileTooLargeException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.CONTENT_TOO_LARGE, "FILE_TOO_LARGE", ex.getMessage(), request);
    }

    
    @ExceptionHandler(UnsupportedFileTypeException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            UnsupportedFileTypeException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_FILE_TYPE", ex.getMessage(), request);
    }

    
    @ExceptionHandler(FileCorruptedException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            FileCorruptedException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.BAD_REQUEST, "FILE_CORRUPTED", ex.getMessage(), request);
    }

    
    @ExceptionHandler(FileOwnershipException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            FileOwnershipException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.FORBIDDEN, "FILE_OWNERSHIP_ERROR", ex.getMessage(), request);
    }

    
    @ExceptionHandler(ParticipantCheckException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            ParticipantCheckException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.FORBIDDEN, "PARTICIPANT_CHECK_FAILED", ex.getMessage(), request);
    }

    
    private ResponseEntity<ExceptionResponse> buildResponse(
            HttpStatus status, String code, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .status(status.value())
                        .error(status.getReasonPhrase())
                        .code(code)
                        .message(message)
                        .path(request.getRequestURI())
                        .build()
        );
    }
}
