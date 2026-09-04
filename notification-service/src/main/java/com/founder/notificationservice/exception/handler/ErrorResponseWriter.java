package com.founder.notificationservice.exception.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.io.IOException;
@Component
@RequiredArgsConstructor
public class ErrorResponseWriter {

    private final ObjectMapper objectMapper;
    private final ErrorResponseFactory errorResponseFactory;

    public void write(
            HttpServletRequest request,
            HttpServletResponse response,
            BusinessErrorCodes errorCode,
            String message) throws IOException {
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setStatus(errorCode.getHttpStatus().value());
        objectMapper.writeValue(response.getWriter(), errorResponseFactory.body(
                errorCode, message, request.getRequestURI()));
    }
}
