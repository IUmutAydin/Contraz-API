package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ClubEmbed;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateSessionMongoRepository;
import com.founder.debateservice.service.document.SessionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SessionServiceTest {

    @Mock
    private DebateSessionMongoRepository repository;

    @Mock
    private DocumentMapper documentMapper;

    @InjectMocks
    private SessionService sessionService;

    @Test
    void updateFromEvent_existingSessionWithoutClub_shouldUpdateAndSave() {
        var document = buildDocument();
        var event = new DebateUpdatedEvent(1, "Updated", "Description", 10, Instant.now(),
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "tr", 2, null, 60, "Rules", List.of("tag"), true);
        when(repository.findByDebateIdIncludingDeleted(1)).thenReturn(Optional.of(document));

        sessionService.updateFromEvent(event);

        verify(documentMapper).updateFromEvent(event, document);
        assertThat(document.getTags()).containsExactly("tag");
        assertThat(document.isDeleted()).isTrue();
        assertThat(document.getClub()).isNull();
        verify(repository).save(document);
    }

    @Test
    void updateFromEvent_existingClub_shouldUpdateClubEmbed() {
        var document = buildDocument();
        var club = ClubEmbed.builder().clubId(7).title("Old Club").build();
        document.setClub(club);
        var event = buildClubEvent();
        when(repository.findByDebateIdIncludingDeleted(1)).thenReturn(Optional.of(document));

        sessionService.updateFromEvent(event);

        verify(documentMapper).updateFromEvent(event, document);
        verify(documentMapper).updateClubFromEvent(event, club);
        verify(documentMapper, never()).toClubEmbed(event);
        verify(repository).save(document);
    }

    @Test
    void updateFromEvent_missingClubEmbed_shouldCreateClubEmbed() {
        var document = buildDocument();
        var club = ClubEmbed.builder().clubId(7).title("Club").build();
        var event = buildClubEvent();
        when(repository.findByDebateIdIncludingDeleted(1)).thenReturn(Optional.of(document));
        when(documentMapper.toClubEmbed(event)).thenReturn(club);

        sessionService.updateFromEvent(event);

        assertThat(document.getClub()).isSameAs(club);
        verify(documentMapper).toClubEmbed(event);
        verify(documentMapper, never()).updateClubFromEvent(any(), any());
        verify(repository).save(document);
    }

    @Test
    void updateFromEvent_missingSession_shouldNotSave() {
        var event = new DebateUpdatedEvent(1, "Updated", "Description", 10, Instant.now(),
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "tr", 2, null, 60, "Rules", List.of(), false);
        when(repository.findByDebateIdIncludingDeleted(1)).thenReturn(Optional.empty());

        sessionService.updateFromEvent(event);

        verify(repository, never()).save(any());
        verifyNoInteractions(documentMapper);
    }

    @Test
    void updateClubSnapshot_delegatesToMongoRepository() {
        sessionService.updateClubSnapshot(7, "Updated Club", "banner-7");

        verify(repository).updateClubSnapshot(7, "Updated Club", "banner-7");
    }

    private DebateSessionDocument buildDocument() {
        return DebateSessionDocument.builder()
                .debateId(1)
                .title("Test")
                .tags(List.of("old"))
                .deleted(false)
                .build();
    }

    private DebateUpdatedEvent buildClubEvent() {
        return new DebateUpdatedEvent(1, "Updated", "Description", 10, Instant.now(),
                "DRAFT", "ONE_VS_ONE", "CLUB", "tr", 2, null, 60, "Rules", List.of("tag"), false,
                7, "Club", "banner", 20);
    }
}
