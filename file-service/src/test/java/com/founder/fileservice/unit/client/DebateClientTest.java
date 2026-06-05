package com.founder.fileservice.unit.client;

import com.founder.fileservice.client.DebateClient;
import com.founder.fileservice.dto.response.ParticipantResponse;
import com.founder.fileservice.exception.error.ParticipantCheckException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class DebateClientTest {

    private MockRestServiceServer mockServer;
    private DebateClient debateClient;

    private static final String BASE_URL = "http://debate-service:8088/api/v1";
    private static final String GATEWAY_SECRET = "test-gateway-secret";
    private static final Integer DEBATE_ID = 42;
    private static final Integer USER_ID = 7;

    @BeforeEach
    void setUp() {
        var requestFactory = new SimpleClientHttpRequestFactory();
        var builder = RestClient.builder()
                .baseUrl(BASE_URL)
                .defaultHeader("X-Gateway-Secret", GATEWAY_SECRET)
                .requestFactory(requestFactory);
        mockServer = MockRestServiceServer.bindTo(builder).build();
        debateClient = new DebateClient(builder.build());
    }

    @Test
    void getParticipant_shouldCallCorrectUrl() {
        var expectedResponse = ParticipantResponse.builder()
                .id(7)
                .side("FOR")
                .role("PARTICIPANT")
                .status("ACCEPTED")
                .user(ParticipantResponse.UserInfo.builder()
                        .userId(7)
                        .firstName("John")
                        .lastName("Doe")
                        .userName("johndoe")
                        .build())
                .build();

        mockServer.expect(requestTo(BASE_URL + "/internal/debates/42/participants/7"))
                .andExpect(header("X-Gateway-Secret", GATEWAY_SECRET))
                .andExpect(header("X-User-Id", "7"))
                .andExpect(header("X-User-Email", "internal@file-service"))
                .andRespond(withSuccess()
                        .body("""
                                {
                                    "id": 7,
                                    "side": "FOR",
                                    "role": "PARTICIPANT",
                                    "status": "ACCEPTED",
                                    "user": {
                                        "userId": 7,
                                        "firstName": "John",
                                        "lastName": "Doe",
                                        "userName": "johndoe"
                                    }
                                }
                                """)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON));

        var result = debateClient.getParticipant(DEBATE_ID, USER_ID);

        assertThat(result).isNotNull();
        assertThat(result.side()).isEqualTo("FOR");
        assertThat(result.user().firstName()).isEqualTo("John");
        mockServer.verify();
    }

    @Test
    void getParticipant_shouldThrowOn404() {
        mockServer.expect(requestTo(BASE_URL + "/internal/debates/42/participants/7"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> debateClient.getParticipant(DEBATE_ID, USER_ID))
                .isInstanceOf(ParticipantCheckException.class);

        mockServer.verify();
    }

    @Test
    void getParticipant_shouldThrowOnRestClientException() {
        mockServer.expect(requestTo(BASE_URL + "/internal/debates/42/participants/7"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> debateClient.getParticipant(DEBATE_ID, USER_ID))
                .isInstanceOf(ParticipantCheckException.class);

        mockServer.verify();
    }
}
