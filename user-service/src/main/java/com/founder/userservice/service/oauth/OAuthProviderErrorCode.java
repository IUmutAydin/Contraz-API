package com.founder.userservice.service.oauth;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Set;

public final class OAuthProviderErrorCode {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final Set<String> ALLOWED_CODES = Set.of(
            "access_denied",
            "invalid_client",
            "invalid_grant",
            "invalid_request",
            "invalid_scope",
            "server_error",
            "temporarily_unavailable",
            "unauthorized_client",
            "unsupported_grant_type",
            "unsupported_response_type");
    private static final String UNRECOGNIZED = "unrecognized";

    private OAuthProviderErrorCode() {
    }

    public static String parse(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return UNRECOGNIZED;
        }
        try {
            JsonNode response = OBJECT_MAPPER.readTree(responseBody);
            if (response == null || !response.isObject()) {
                return UNRECOGNIZED;
            }
            JsonNode error = response.get("error");
            if (error == null || !error.isTextual() || !ALLOWED_CODES.contains(error.textValue())) {
                return UNRECOGNIZED;
            }
            return error.textValue();
        } catch (JsonProcessingException | RuntimeException exception) {
            return UNRECOGNIZED;
        }
    }
}
