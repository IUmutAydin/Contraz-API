package com.founder.fileservice.client;

import com.founder.fileservice.dto.response.ParticipantResponse;
import com.founder.fileservice.exception.error.ParticipantCheckException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Slf4j
@Component
public class DebateClient {

    private final RestClient restClient;

    
    public DebateClient(RestClient restClient) {
        this.restClient = restClient;
    }

    
    public ParticipantResponse getParticipant(Integer debateId, Integer userId) {
        try {
            return restClient.get()
                    .uri("/internal/debates/{debateId}/participants/{userId}", debateId, userId)
                    .header("X-User-Id", String.valueOf(userId))
                    .header("X-User-Email", "internal@file-service")
                    .retrieve()
                    .body(ParticipantResponse.class);
        } catch (RestClientException e) {
            log.error("Failed to fetch participant: debateId={}, userId={}", debateId, userId, e);
            throw new ParticipantCheckException(debateId, userId);
        }
    }
}
