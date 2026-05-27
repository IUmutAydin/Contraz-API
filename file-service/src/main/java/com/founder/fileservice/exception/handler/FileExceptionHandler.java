package com.founder.fileservice.exception.handler;

import com.founder.fileservice.exception.error.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

import static com.founder.fileservice.exception.handler.BusinessErrorCodes.*;

@RestControllerAdvice
@Order(1)
public class FileExceptionHandler {

    @ExceptionHandler(FileNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            FileNotFoundException ex, HttpServletRequest request) {
        return buildResponse(FILE_NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler(FileTooLargeException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            FileTooLargeException ex, HttpServletRequest request) {
        return buildResponse(FILE_TOO_LARGE, ex.getMessage(), request);
    }

    @ExceptionHandler(UnsupportedFileTypeException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            UnsupportedFileTypeException ex, HttpServletRequest request) {
        return buildResponse(UNSUPPORTED_FILE_TYPE, ex.getMessage(), request);
    }

    @ExceptionHandler(FileOwnershipException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            FileOwnershipException ex, HttpServletRequest request) {
        return buildResponse(FILE_OWNERSHIP_ERROR, ex.getMessage(), request);
    }

    @ExceptionHandler(ParticipantCheckException.class)
    public ResponseEntity<ExceptionResponse> handleException(
            ParticipantCheckException ex, HttpServletRequest request) {
        return buildResponse(PARTICIPANT_CHECK_FAILED, ex.getMessage(), request);
    }

    private ResponseEntity<ExceptionResponse> buildResponse(
            BusinessErrorCodes errorCode, String message, HttpServletRequest request) {
        return ResponseEntity.status(errorCode.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .status(errorCode.getHttpStatus().value())
                        .error(errorCode.getHttpStatus().getReasonPhrase())
                        .code(String.valueOf(errorCode.getCode()))
                        .message(message)
                        .path(request.getRequestURI())
                        .build()
        );
    }
}
