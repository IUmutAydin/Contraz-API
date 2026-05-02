package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.embed.EventItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.fixture.DocumentFixture;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateParticipantMongoRepository;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ParticipantDocumentServiceTest {

    @Mock
    private DebateParticipantMongoRepository repository;

    @Mock
    private DocumentMapper documentMapper;

    @InjectMocks
    private ParticipantDocumentService participantDocumentService;

    private static final Integer DEBATE_ID = 1;

    @Test
    void addParticipant_shouldDelegate() {
        ParticipantItem item = DocumentFixture.participantItem(1, 10, "DEBATER", "FOR", "ACCEPTED");
        participantDocumentService.addParticipant(DEBATE_ID, item);
        verify(repository).addParticipant(DEBATE_ID, item);
    }

    @Test
    void updateParticipantStatus_shouldDelegate() {
        participantDocumentService.updateParticipantStatus(DEBATE_ID, 5, "LEFT");
        verify(repository).updateParticipantStatus(DEBATE_ID, 5, "LEFT");
    }

    @Test
    void updateParticipantRole_shouldDelegate() {
        participantDocumentService.updateParticipantRole(DEBATE_ID, 5, "MODERATOR");
        verify(repository).updateParticipantRole(DEBATE_ID, 5, "MODERATOR");
    }

    @Test
    void addEvent_shouldDelegate() {
        EventItem event = EventItem.builder()
                .participantId(5)
                .event("LEFT")
                .reason("test")
                .timestamp(java.time.Instant.now())
                .build();
        participantDocumentService.addEvent(DEBATE_ID, event);
        verify(repository).addEvent(DEBATE_ID, event);
    }

    @Test
    void getParticipants_shouldDelegate() {
        when(repository.findParticipantsList(DEBATE_ID)).thenReturn(List.of());
        List<ParticipantItem> result = participantDocumentService.getParticipants(DEBATE_ID);
        assertThat(result).isEmpty();
        verify(repository).findParticipantsList(DEBATE_ID);
    }

    @Test
    void findActiveParticipant_shouldDelegate() {
        ParticipantItem item = DocumentFixture.participantItem(1, 10, "DEBATER", "FOR", "ACCEPTED");
        when(repository.findActiveParticipant(DEBATE_ID, 10)).thenReturn(Optional.of(item));
        Optional<ParticipantItem> result = participantDocumentService.findActiveParticipant(DEBATE_ID, 10);
        assertThat(result).isPresent();
        verify(repository).findActiveParticipant(DEBATE_ID, 10);
    }

    @Test
    void countAcceptedParticipants_shouldDelegate() {
        when(repository.countAcceptedParticipants(DEBATE_ID)).thenReturn(5L);
        long result = participantDocumentService.countAcceptedParticipants(DEBATE_ID);
        assertThat(result).isEqualTo(5L);
    }

    @Test
    void isParticipant_shouldDelegate() {
        when(repository.isParticipant(DEBATE_ID, 10)).thenReturn(true);
        assertThat(participantDocumentService.isParticipant(DEBATE_ID, 10)).isTrue();
    }

    @Test
    void isInvited_shouldDelegate() {
        when(repository.isInvited(DEBATE_ID, 10)).thenReturn(false);
        assertThat(participantDocumentService.isInvited(DEBATE_ID, 10)).isFalse();
    }
}
