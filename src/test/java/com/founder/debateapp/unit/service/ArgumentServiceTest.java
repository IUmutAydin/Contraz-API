package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ArgumentItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.fixture.UserFixture;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateActionMongoRepository;
import com.founder.debateapp.service.document.debate.ArgumentService;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.document.debate.SessionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ArgumentServiceTest {

    @Mock
    private DebateActionMongoRepository repository;

    @Mock
    private SessionService sessionService;

    @Mock
    private ParticipantDocumentService participantDocumentService;

    @Mock
    private DocumentMapper documentMapper;

    @InjectMocks
    private ArgumentService argumentService;

    private static final Integer DEBATE_ID = 1;

    private DebateSessionDocument liveSession() {
        DebateSessionDocument session = new DebateSessionDocument();
        session.setDebateId(DEBATE_ID);
        session.setStatus("LIVE");
        return session;
    }

    private DebateSessionDocument notLiveSession() {
        DebateSessionDocument session = new DebateSessionDocument();
        session.setDebateId(DEBATE_ID);
        session.setStatus("WAITING");
        return session;
    }

    private ParticipantItem participantItem(String role) {
        return ParticipantItem.builder()
                .participantId(10)
                .user(UserEmbed.builder().userId(2).firstName("Participant").build())
                .side("FOR")
                .role(role)
                .status("ACCEPTED")
                .build();
    }

    private DebateActionDocument actionDocument() {
        DebateActionDocument doc = DebateActionDocument.builder()
                .session(SessionEmbed.builder().debateId(DEBATE_ID).build())
                .arguments(new ArrayList<>())
                .build();
        return doc;
    }

    private ArgumentItem argumentItem(Integer userId, String argumentId) {
        return ArgumentItem.builder()
                .argumentId(argumentId)
                .participantId(10)
                .user(UserEmbed.builder().userId(userId).firstName("User").build())
                .side("FOR")
                .content("content")
                .createdAt(Instant.now())
                .build();
    }

    @Test
    void addArgument_liveDebate_participant_shouldAdd() {
        User user = UserFixture.participant();
        var request = new ArgumentCreateRequest("My argument", null);
        var session = liveSession();
        var participant = participantItem("DEBATER");
        var doc = actionDocument();
        var userEmbed = UserEmbed.builder().userId(user.getId()).build();

        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(session);
        when(participantDocumentService.findActiveParticipant(DEBATE_ID, user.getId()))
                .thenReturn(Optional.of(participant));
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.of(doc));
        when(documentMapper.toUserEmbed(user)).thenReturn(userEmbed);
        when(repository.save(any(DebateActionDocument.class))).thenAnswer(inv -> inv.getArgument(0));

        ArgumentResponse expected = new ArgumentResponse("arg-1", 10, user.getId(), "Participant",
                "User", "participant", "FOR", "My argument", null, null, null);
        when(documentMapper.toArgumentResponse(any(ArgumentItem.class))).thenReturn(expected);

        ArgumentResponse result = argumentService.addArgument(DEBATE_ID, user, request);

        assertThat(result).isNotNull();
        assertThat(result.content()).isEqualTo("My argument");

        ArgumentCaptor<DebateActionDocument> captor = ArgumentCaptor.forClass(DebateActionDocument.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getArguments()).hasSize(1);
        assertThat(captor.getValue().getArguments().get(0).getContent()).isEqualTo("My argument");
    }

    @Test
    void addArgument_notLiveDebate_shouldThrow() {
        User user = UserFixture.participant();
        var request = new ArgumentCreateRequest("arg", null);

        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(notLiveSession());

        assertThatThrownBy(() -> argumentService.addArgument(DEBATE_ID, user, request))
                .isInstanceOf(DebateNotLiveException.class);

        verifyNoInteractions(participantDocumentService, repository, documentMapper);
    }

    @Test
    void addArgument_notParticipant_shouldThrow() {
        User user = UserFixture.stranger();
        var request = new ArgumentCreateRequest("arg", null);

        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(liveSession());
        when(participantDocumentService.findActiveParticipant(DEBATE_ID, user.getId()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> argumentService.addArgument(DEBATE_ID, user, request))
                .isInstanceOf(NotParticipantException.class);

        verifyNoInteractions(repository, documentMapper);
    }

    @Test
    void addArgument_observer_shouldThrow() {
        User user = UserFixture.observer();
        var request = new ArgumentCreateRequest("arg", null);
        var participant = participantItem("OBSERVER");

        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(liveSession());
        when(participantDocumentService.findActiveParticipant(DEBATE_ID, user.getId()))
                .thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> argumentService.addArgument(DEBATE_ID, user, request))
                .isInstanceOf(ObserverNotAllowedException.class);

        verifyNoInteractions(repository, documentMapper);
    }

    @Test
    void updateArgument_owner_shouldUpdate() {
        User user = UserFixture.participant();
        var request = new ArgumentUpdateRequest("updated content", "http://img.png");
        var session = liveSession();
        var arg = argumentItem(user.getId(), "arg-1");
        var doc = actionDocument();
        doc.getArguments().add(arg);

        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(session);
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.of(doc));
        when(repository.save(any(DebateActionDocument.class))).thenAnswer(inv -> inv.getArgument(0));

        var updatedArg = ArgumentItem.builder()
                .argumentId("arg-1")
                .participantId(10)
                .user(UserEmbed.builder().userId(user.getId()).build())
                .side("FOR")
                .content("updated content")
                .mediaUrl("http://img.png")
                .createdAt(arg.getCreatedAt())
                .updatedAt(Instant.now())
                .build();
        when(repository.findArgumentById(eq(DEBATE_ID), eq("arg-1"))).thenReturn(Optional.of(updatedArg));

        ArgumentResponse expectedResponse = new ArgumentResponse("arg-1", 10, user.getId(), "Participant",
                "User", "participant", "FOR", "updated content", "http://img.png", null, null);
        when(documentMapper.toArgumentResponse(updatedArg)).thenReturn(expectedResponse);

        ArgumentResponse result = argumentService.updateArgument(DEBATE_ID, "arg-1", user, request);

        assertThat(result).isNotNull();
        assertThat(result.content()).isEqualTo("updated content");
        assertThat(result.mediaUrl()).isEqualTo("http://img.png");
    }

    @Test
    void updateArgument_notOwner_shouldThrow() {
        User owner = UserFixture.participant();
        User stranger = UserFixture.stranger();
        var request = new ArgumentUpdateRequest("updated", null);
        var arg = argumentItem(owner.getId(), "arg-1");

        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(liveSession());
        when(repository.findArgumentById(DEBATE_ID, "arg-1")).thenReturn(Optional.of(arg));

        assertThatThrownBy(() -> argumentService.updateArgument(DEBATE_ID, "arg-1", stranger, request))
                .isInstanceOf(NotOwnerException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void updateArgument_notLive_shouldThrow() {
        User user = UserFixture.participant();
        var request = new ArgumentUpdateRequest("updated", null);

        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(notLiveSession());

        assertThatThrownBy(() -> argumentService.updateArgument(DEBATE_ID, "arg-1", user, request))
                .isInstanceOf(DebateNotLiveException.class);

        verifyNoInteractions(repository);
    }

    @Test
    void getArguments_noCursor_shouldReturnRecent() {
        int limit = 5;
        List<ArgumentItem> items = List.of(
                argumentItem(1, "arg-1"),
                argumentItem(2, "arg-2")
        );

        when(repository.findRecentArguments(DEBATE_ID, limit + 1)).thenReturn(items);

        when(documentMapper.toArgumentResponse(any(ArgumentItem.class))).thenAnswer(inv -> {
            ArgumentItem a = inv.getArgument(0);
            return new ArgumentResponse(a.getArgumentId(), a.getParticipantId(),
                    a.getUser().getUserId(), null, null, null, a.getSide(),
                    a.getContent(), a.getMediaUrl(), a.getCreatedAt(), a.getUpdatedAt());
        });

        ArgumentPageResponse expected = new ArgumentPageResponse(List.of(), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        ArgumentPageResponse result = argumentService.getArguments(DEBATE_ID, null, null, limit);

        assertThat(result).isNotNull();
        verify(repository).findRecentArguments(DEBATE_ID, limit + 1);
        verify(documentMapper).toArgumentPageResponse(anyList(), eq(false), eq(false));
    }

    @Test
    void getArguments_withCursor_shouldPaginate() {
        int limit = 5;
        String cursor = "arg-5";
        Instant cursorTime = Instant.now().minusSeconds(60);

        ArgumentItem cursorArg = ArgumentItem.builder()
                .argumentId(cursor)
                .createdAt(cursorTime)
                .build();

        when(repository.findArgumentById(DEBATE_ID, cursor)).thenReturn(Optional.of(cursorArg));

        List<ArgumentItem> beforeItems = List.of(
                argumentItem(1, "arg-3"),
                argumentItem(2, "arg-4")
        );
        when(repository.findArgumentsBefore(DEBATE_ID, cursorTime, limit + 1)).thenReturn(beforeItems);

        when(documentMapper.toArgumentResponse(any(ArgumentItem.class))).thenAnswer(inv -> {
            ArgumentItem a = inv.getArgument(0);
            return new ArgumentResponse(a.getArgumentId(), a.getParticipantId(),
                    a.getUser().getUserId(), null, null, null, a.getSide(),
                    a.getContent(), a.getMediaUrl(), a.getCreatedAt(), a.getUpdatedAt());
        });

        ArgumentPageResponse expected = new ArgumentPageResponse(List.of(), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        ArgumentPageResponse result = argumentService.getArguments(DEBATE_ID, cursor, "BEFORE", limit);

        assertThat(result).isNotNull();
        verify(repository).findArgumentsBefore(DEBATE_ID, cursorTime, limit + 1);
    }
}
