package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.exception.error.debate.DebateAccessDeniedException;
import com.founder.debateapp.exception.error.debate.DebateNotFoundException;
import com.founder.debateapp.fixture.DocumentFixture;
import com.founder.debateapp.repository.mongo.DebateSessionMongoRepository;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.document.debate.SessionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SessionServiceTest {

    @Mock
    private DebateSessionMongoRepository repository;

    @Mock
    private ParticipantDocumentService participantDocumentService;

    @InjectMocks
    private SessionService sessionService;

    @Test
    void save_shouldDelegate() {
        DebateSessionDocument document = DocumentFixture.publicSession(1);
        when(repository.save(document)).thenReturn(document);

        DebateSessionDocument result = sessionService.save(document);

        assertThat(result).isEqualTo(document);
        verify(repository).save(document);
    }

    @Test
    void findByDebateId_found() {
        DebateSessionDocument document = DocumentFixture.publicSession(1);
        when(repository.findByDebateId(1)).thenReturn(Optional.of(document));

        Optional<DebateSessionDocument> result = sessionService.findByDebateId(1);

        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(document);
        verify(repository).findByDebateId(1);
    }

    @Test
    void findByDebateId_notFound() {
        when(repository.findByDebateId(99)).thenReturn(Optional.empty());

        Optional<DebateSessionDocument> result = sessionService.findByDebateId(99);

        assertThat(result).isEmpty();
        verify(repository).findByDebateId(99);
    }

    @Test
    void findByDebateIdOrThrow_found() {
        DebateSessionDocument document = DocumentFixture.publicSession(1);
        when(repository.findByDebateId(1)).thenReturn(Optional.of(document));

        DebateSessionDocument result = sessionService.findByDebateIdOrThrow(1);

        assertThat(result).isEqualTo(document);
        verify(repository).findByDebateId(1);
    }

    @Test
    void findByDebateIdOrThrow_notFound_shouldThrow() {
        when(repository.findByDebateId(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> sessionService.findByDebateIdOrThrow(99))
                .isInstanceOf(DebateNotFoundException.class);

        verify(repository).findByDebateId(99);
    }

    @Test
    void findByDebateIdWithReadAccess_public_shouldReturn() {
        DebateSessionDocument document = DocumentFixture.publicSession(1);
        when(repository.findByDebateId(1)).thenReturn(Optional.of(document));

        DebateSessionDocument result = sessionService.findByDebateIdWithReadAccess(1, 10);

        assertThat(result).isEqualTo(document);
        verify(repository).findByDebateId(1);
        verifyNoInteractions(participantDocumentService);
    }

    @Test
    void findByDebateIdWithReadAccess_inviteOnlyParticipant_shouldReturn() {
        DebateSessionDocument document = DocumentFixture.inviteOnlySession(1);
        when(repository.findByDebateId(1)).thenReturn(Optional.of(document));
        when(participantDocumentService.isParticipant(1, 10)).thenReturn(true);

        DebateSessionDocument result = sessionService.findByDebateIdWithReadAccess(1, 10);

        assertThat(result).isEqualTo(document);
        verify(participantDocumentService).isParticipant(1, 10);
    }

    @Test
    void findByDebateIdWithReadAccess_inviteOnlyStranger_shouldThrow() {
        DebateSessionDocument document = DocumentFixture.inviteOnlySession(1);
        when(repository.findByDebateId(1)).thenReturn(Optional.of(document));
        when(participantDocumentService.isParticipant(1, 10)).thenReturn(false);

        assertThatThrownBy(() -> sessionService.findByDebateIdWithReadAccess(1, 10))
                .isInstanceOf(DebateAccessDeniedException.class);
        verify(participantDocumentService).isParticipant(1, 10);
    }

    @Test
    void findByDebateIdWithReadAccess_notFound_shouldThrow() {
        when(repository.findByDebateId(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> sessionService.findByDebateIdWithReadAccess(99, 10))
                .isInstanceOf(DebateNotFoundException.class);
    }

    @Test
    void search_shouldDelegate() {
        Pageable pageable = PageRequest.of(0, 10);
        when(repository.search("LIVE", "PUBLIC", "OPEN", List.of("test"), "keyword", true, pageable))
                .thenReturn(new PageImpl<>(List.of()));

        var result = sessionService.search("LIVE", "PUBLIC", "OPEN", List.of("test"), "keyword", true, pageable);

        assertThat(result).isNotNull();
        assertThat(result.getContent()).isEmpty();
        verify(repository).search("LIVE", "PUBLIC", "OPEN", List.of("test"), "keyword", true, pageable);
    }
}
