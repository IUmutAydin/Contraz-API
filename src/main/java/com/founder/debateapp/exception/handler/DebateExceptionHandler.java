package com.founder.debateapp.exception.handler;

import com.founder.debateapp.exception.error.debate.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

import static com.founder.debateapp.exception.handler.BusinessErrorCodes.*;

@RestControllerAdvice
@Order(1)
public class DebateExceptionHandler {

    @ExceptionHandler(DebateNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(DebateNotFoundException exp) {
        return buildResponse(DEBATE_NOT_FOUND, exp);
    }

    @ExceptionHandler(DebateNotLiveException.class)
    public ResponseEntity<ExceptionResponse> handleException(DebateNotLiveException exp) {
        return buildResponse(DEBATE_NOT_LIVE, exp);
    }

    @ExceptionHandler(DebateAccessDeniedException.class)
    public ResponseEntity<ExceptionResponse> handleException(DebateAccessDeniedException exp) {
        return buildResponse(DEBATE_ACCESS_DENIED, exp);
    }

    @ExceptionHandler(NotParticipantException.class)
    public ResponseEntity<ExceptionResponse> handleException(NotParticipantException exp) {
        return buildResponse(NOT_PARTICIPANT, exp);
    }

    @ExceptionHandler(ObserverNotAllowedException.class)
    public ResponseEntity<ExceptionResponse> handleException(ObserverNotAllowedException exp) {
        return buildResponse(OBSERVER_NOT_ALLOWED, exp);
    }

    @ExceptionHandler(NotOwnerException.class)
    public ResponseEntity<ExceptionResponse> handleException(NotOwnerException exp) {
        return buildResponse(NOT_OWNER, exp);
    }

    @ExceptionHandler(ArgumentNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(ArgumentNotFoundException exp) {
        return buildResponse(ARGUMENT_NOT_FOUND, exp);
    }

    @ExceptionHandler(MessageNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(MessageNotFoundException exp) {
        return buildResponse(MESSAGE_NOT_FOUND, exp);
    }

    private ResponseEntity<ExceptionResponse> buildResponse(BusinessErrorCodes code, RuntimeException exp) {
        return ResponseEntity.status(code.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(code.getCode())
                        .businessErrorDescription(code.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }
}
