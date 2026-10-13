package com.founder.userservice.unit.service.oauth;

import com.founder.userservice.service.oauth.OAuthProviderErrorCode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OAuthProviderErrorCodeTest {

    @Test
    void parse_knownProviderError_returnsAllowlistedCode() {
        var result = OAuthProviderErrorCode.parse("""
                {"error":"invalid_grant","error_description":"authorization code is invalid"}
                """);

        assertThat(result).isEqualTo("invalid_grant");
    }

    @Test
    void parse_unknownProviderError_returnsUnrecognizedWithoutLeakingValue() {
        var result = OAuthProviderErrorCode.parse("""
                {"error":"private_provider_detail","error_description":"sensitive response body"}
                """);

        assertThat(result).isEqualTo("unrecognized");
    }

    @Test
    void parse_malformedResponse_returnsUnrecognized() {
        assertThat(OAuthProviderErrorCode.parse("not-json")).isEqualTo("unrecognized");
        assertThat(OAuthProviderErrorCode.parse(null)).isEqualTo("unrecognized");
    }
}
