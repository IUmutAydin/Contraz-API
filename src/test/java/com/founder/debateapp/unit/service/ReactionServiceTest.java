package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.ReactionItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.dto.response.debate.ReactionResponse;
import com.founder.debateapp.entity.debate.ReactionType;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.exception.error.debate.DebateNotLiveException;
import com.founder.debateapp.exception.error.debate.NotParticipantException;
import com.founder.debateapp.exception.error.debate.ObserverNotAllowedException;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateActionMongoRepository;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.document.debate.ReactionService;
import com.founder.debateapp.service.document.debate.SessionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReactionServiceTest {

    @Mock
    private DebateActionMongoRepository repository;

    @Mock
    private SessionService sessionService;

    @Mock
    private ParticipantDocumentService participantDocumentService;

    @Mock
    private DocumentMapper documentMapper;

    @InjectMocks
    private ReactionService reactionService;

    private final Integer debateId = 1;
    private final String argumentId = "arg-123";

    private User buildUser() {
        return User.builder()
                .id(10)
                .firstName("Ahmet")
                .lastName("Yilmaz")
                .userName("ahmety")
                .email("ahmet@test.com")
                .password("pass")
                .enabled(true)
                .build();
    }

    private DebateSessionDocument buildLiveSession() {
        return DebateSessionDocument.builder()
                .debateId(debateId)
                .status("LIVE")
                .build();
    }

    private DebateSessionDocument buildNotLiveSession() {
        return DebateSessionDocument.builder()
                .debateId(debateId)
                .status("COMPLETED")
                .build();
    }

    private ParticipantItem buildParticipant(String role) {
        return ParticipantItem.builder()
                .participantId(1)
                .user(UserEmbed.builder().userId(10).firstName("Ahmet").lastName("Yilmaz").userName("ahmety").build())
                .role(role)
                .status("ACTIVE")
                .side("FOR")
                .build();
    }

    @Test
    void addReaction_liveDebate_participant_shouldAdd() {
        var user = buildUser();
        var session = buildLiveSession();
        var participant = buildParticipant("DEBATER");
        var request = new ReactionRequest(ReactionType.FIRE);
        var userEmbed = UserEmbed.builder().userId(10).firstName("Ahmet").lastName("Yilmaz").userName("ahmety").build();

        when(sessionService.findByDebateIdOrThrow(debateId)).thenReturn(session);
        when(participantDocumentService.findActiveParticipant(debateId, user.getId())).thenReturn(Optional.of(participant));
        when(repository.findByDebateId(debateId)).thenReturn(Optional.empty());
        when(repository.save(any(DebateActionDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        when(documentMapper.toUserEmbed(user)).thenReturn(userEmbed);
        when(documentMapper.toReactionResponse(any(ReactionItem.class))).thenReturn(
                new ReactionResponse(argumentId, 10, "Ahmet", "Yilmaz", "ahmety", "FIRE", Instant.now())
        );

        var response = reactionService.addReaction(debateId, argumentId, user, request);

        assertThat(response).isNotNull();
        assertThat(response.argumentId()).isEqualTo(argumentId);
        assertThat(response.userId()).isEqualTo(10);
        assertThat(response.type()).isEqualTo("FIRE");

        var docCaptor = ArgumentCaptor.forClass(DebateActionDocument.class);
        verify(repository, times(2)).save(docCaptor.capture());
        var saves = docCaptor.getAllValues();

        assertThat(saves.get(0).getSession().getDebateId()).isEqualTo(debateId);
        assertThat(saves.get(1).getReactions()).hasSize(1);
        assertThat(saves.get(1).getReactions().get(0).getArgumentId()).isEqualTo(argumentId);
        assertThat(saves.get(1).getReactions().get(0).getType()).isEqualTo("FIRE");

        verify(documentMapper).toUserEmbed(user);
        verify(documentMapper).toReactionResponse(any(ReactionItem.class));
    }

    @Test
    void addReaction_notLiveDebate_shouldThrow() {
        var user = buildUser();
        var session = buildNotLiveSession();
        var request = new ReactionRequest(ReactionType.HEART);

        when(sessionService.findByDebateIdOrThrow(debateId)).thenReturn(session);

        assertThatThrownBy(() -> reactionService.addReaction(debateId, argumentId, user, request))
                .isInstanceOf(DebateNotLiveException.class);

        verify(participantDocumentService, never()).findActiveParticipant(anyInt(), anyInt());
        verify(repository, never()).findByDebateId(anyInt());
        verify(repository, never()).save(any());
    }

    @Test
    void addReaction_notParticipant_shouldThrow() {
        var user = buildUser();
        var session = buildLiveSession();
        var request = new ReactionRequest(ReactionType.CLAP);

        when(sessionService.findByDebateIdOrThrow(debateId)).thenReturn(session);
        when(participantDocumentService.findActiveParticipant(debateId, user.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reactionService.addReaction(debateId, argumentId, user, request))
                .isInstanceOf(NotParticipantException.class);

        verify(repository, never()).findByDebateId(anyInt());
        verify(repository, never()).save(any());
    }

    @Test
    void addReaction_observer_shouldThrow() {
        var user = buildUser();
        var session = buildLiveSession();
        var participant = buildParticipant("OBSERVER");
        var request = new ReactionRequest(ReactionType.THUMBS_UP);

        when(sessionService.findByDebateIdOrThrow(debateId)).thenReturn(session);
        when(participantDocumentService.findActiveParticipant(debateId, user.getId())).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> reactionService.addReaction(debateId, argumentId, user, request))
                .isInstanceOf(ObserverNotAllowedException.class);

        verify(repository, never()).findByDebateId(anyInt());
        verify(repository, never()).save(any());
    }
}
