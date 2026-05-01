package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.embed.EventItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.fixture.DocumentFixture;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateParticipantMongoRepository;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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
    void findOrCreate_existing_shouldReturn() {
        var existing = DocumentFixture.participantDocument(DEBATE_ID, List.of());
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.of(existing));

        DebateParticipantDocument result = participantDocumentService.findOrCreate(DEBATE_ID);

        assertThat(result).isSameAs(existing);
        verify(repository).findByDebateId(DEBATE_ID);
        verify(repository, never()).save(any());
    }

    @Test
    void findOrCreate_notExisting_shouldCreate() {
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.empty());
        when(repository.save(any(DebateParticipantDocument.class))).thenAnswer(inv -> inv.getArgument(0));

        DebateParticipantDocument result = participantDocumentService.findOrCreate(DEBATE_ID);

        assertThat(result).isNotNull();
        assertThat(result.getSession().getDebateId()).isEqualTo(DEBATE_ID);

        ArgumentCaptor<DebateParticipantDocument> captor = ArgumentCaptor.forClass(DebateParticipantDocument.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getSession().getDebateId()).isEqualTo(DEBATE_ID);
    }

    @Test
    void addParticipant_shouldAddAndSave() {
        var doc = DocumentFixture.participantDocument(DEBATE_ID, List.of());
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.of(doc));
        when(repository.save(any(DebateParticipantDocument.class))).thenAnswer(inv -> inv.getArgument(0));

        ParticipantItem item = DocumentFixture.participantItem(1, 10, "DEBATER", "FOR", "ACCEPTED");

        participantDocumentService.addParticipant(DEBATE_ID, item);

        ArgumentCaptor<DebateParticipantDocument> captor = ArgumentCaptor.forClass(DebateParticipantDocument.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getParticipants()).hasSize(1);
        assertThat(captor.getValue().getParticipants().get(0)).isSameAs(item);
    }

    @Test
    void addParticipant_duplicateId_shouldReplace() {
        ParticipantItem original = DocumentFixture.participantItem(1, 10, "DEBATER", "FOR", "ACCEPTED");
        var doc = DocumentFixture.participantDocument(DEBATE_ID, List.of(original));
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.of(doc));
        when(repository.save(any(DebateParticipantDocument.class))).thenAnswer(inv -> inv.getArgument(0));

        ParticipantItem replacement = DocumentFixture.participantItem(1, 10, "DEBATER", "AGAINST", "ACCEPTED");

        participantDocumentService.addParticipant(DEBATE_ID, replacement);

        ArgumentCaptor<DebateParticipantDocument> captor = ArgumentCaptor.forClass(DebateParticipantDocument.class);
        verify(repository).save(captor.capture());
        List<ParticipantItem> participants = captor.getValue().getParticipants();
        assertThat(participants).hasSize(1);
        assertThat(participants.get(0).getSide()).isEqualTo("AGAINST");
        assertThat(participants.get(0)).isSameAs(replacement);
    }

    @Test
    void updateParticipantStatus_found_shouldUpdate() {
        ParticipantItem item = DocumentFixture.participantItem(5, 10, "DEBATER", "FOR", "ACCEPTED");
        var doc = DocumentFixture.participantDocument(DEBATE_ID, List.of(item));
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.of(doc));
        when(repository.save(any(DebateParticipantDocument.class))).thenAnswer(inv -> inv.getArgument(0));

        participantDocumentService.updateParticipantStatus(DEBATE_ID, 5, "LEFT");

        ArgumentCaptor<DebateParticipantDocument> captor = ArgumentCaptor.forClass(DebateParticipantDocument.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getParticipants().get(0).getStatus()).isEqualTo("LEFT");
    }

    @Test
    void updateParticipantStatus_notFound_shouldNotSave() {
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.empty());

        participantDocumentService.updateParticipantStatus(DEBATE_ID, 99, "LEFT");

        verify(repository, never()).save(any());
    }

    @Test
    void addEvent_shouldAddAndSave() {
        var doc = DocumentFixture.participantDocument(DEBATE_ID, List.of());
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.of(doc));
        when(repository.save(any(DebateParticipantDocument.class))).thenAnswer(inv -> inv.getArgument(0));

        EventItem event = EventItem.builder()
                .participantId(5)
                .event("LEFT")
                .reason("test")
                .timestamp(java.time.Instant.now())
                .build();

        participantDocumentService.addEvent(DEBATE_ID, event);

        ArgumentCaptor<DebateParticipantDocument> captor = ArgumentCaptor.forClass(DebateParticipantDocument.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getEvents()).hasSize(1);
        assertThat(captor.getValue().getEvents().get(0)).isSameAs(event);
    }

    @Test
    void getParticipants_found_shouldReturnList() {
        ParticipantItem p1 = DocumentFixture.participantItem(1, 10, "DEBATER", "FOR", "ACCEPTED");
        ParticipantItem p2 = DocumentFixture.participantItem(2, 20, "DEBATER", "AGAINST", "ACCEPTED");
        var doc = DocumentFixture.participantDocument(DEBATE_ID, List.of(p1, p2));
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.of(doc));

        List<ParticipantItem> result = participantDocumentService.getParticipants(DEBATE_ID);

        assertThat(result).hasSize(2);
        assertThat(result).containsExactly(p1, p2);
    }

    @Test
    void getParticipants_notFound_shouldReturnEmpty() {
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.empty());

        List<ParticipantItem> result = participantDocumentService.getParticipants(DEBATE_ID);

        assertThat(result).isEmpty();
    }

    @Test
    void findActiveParticipant_shouldDelegate() {
        ParticipantItem item = DocumentFixture.participantItem(1, 10, "DEBATER", "FOR", "ACCEPTED");
        when(repository.findActiveParticipant(DEBATE_ID, 10)).thenReturn(Optional.of(item));

        Optional<ParticipantItem> result = participantDocumentService.findActiveParticipant(DEBATE_ID, 10);

        assertThat(result).isPresent();
        assertThat(result.get()).isSameAs(item);
        verify(repository).findActiveParticipant(DEBATE_ID, 10);
    }

    @Test
    void countAcceptedParticipants_shouldDelegate() {
        when(repository.countAcceptedParticipants(DEBATE_ID)).thenReturn(5L);

        long result = participantDocumentService.countAcceptedParticipants(DEBATE_ID);

        assertThat(result).isEqualTo(5L);
        verify(repository).countAcceptedParticipants(DEBATE_ID);
    }

    @Test
    void isParticipant_shouldDelegate() {
        when(repository.isParticipant(DEBATE_ID, 10)).thenReturn(true);

        boolean result = participantDocumentService.isParticipant(DEBATE_ID, 10);

        assertThat(result).isTrue();
        verify(repository).isParticipant(DEBATE_ID, 10);
    }

    @Test
    void isInvited_shouldDelegate() {
        when(repository.isInvited(DEBATE_ID, 10)).thenReturn(false);

        boolean result = participantDocumentService.isInvited(DEBATE_ID, 10);

        assertThat(result).isFalse();
        verify(repository).isInvited(DEBATE_ID, 10);
    }
}
