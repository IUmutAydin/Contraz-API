package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.embed.ReactionItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.dto.response.debate.ReactionResponse;
import com.founder.debateapp.document.debate.ReactionType;
import com.founder.debateapp.exception.error.debate.DebateNotLiveException;
import com.founder.debateapp.exception.error.debate.DuplicateReactionException;
import com.founder.debateapp.exception.error.debate.NotParticipantException;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateActionMongoRepository;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import com.founder.debateapp.service.document.ReactionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReactionServiceTest {

    @Mock private DebateActionMongoRepository repository;
    @Mock private DocumentMapper documentMapper;
    @Mock private DebateDocumentHelper helper;

    @InjectMocks private ReactionService reactionService;

    private UserEmbed buildUserEmbed(Integer userId) {
        return UserEmbed.builder().userId(userId).firstName("John").lastName("Doe").userName("johndoe").build();
    }

    private DebateActionDocument buildActionDocument() {
        return DebateActionDocument.builder()
                .session(SessionEmbed.builder().debateId(1).build()).build();
    }

    @Test
    void addReaction_validReaction_shouldAddAndReturn() {
        var userEmbed = buildUserEmbed(10);
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);
        var doc = buildActionDocument();
        when(repository.findByDebateId(1)).thenReturn(Optional.of(doc));
        when(repository.existsReaction(1, "arg-1", 10)).thenReturn(false);
        when(repository.save(any(DebateActionDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        var response = new ReactionResponse("arg-1",
                new ReactionResponse.UserInfo(10, "John", "Doe", "johndoe"),
                "FIRE", Instant.now());
        when(documentMapper.toReactionResponse(any(ReactionItem.class))).thenReturn(response);

        var result = reactionService.addReaction(1, "arg-1", 10, new ReactionRequest(ReactionType.FIRE));

        assertThat(result).isNotNull();
        assertThat(result.argumentId()).isEqualTo("arg-1");
        assertThat(result.type()).isEqualTo("FIRE");
        assertThat(result.user().userId()).isEqualTo(10);
        verify(repository).save(any(DebateActionDocument.class));
    }

    @Test
    void addReaction_profileNotFound_shouldUseMinimalUserEmbed() {
        var minimalUser = UserEmbed.builder().userId(10).build();
        when(helper.resolveUserEmbed(10)).thenReturn(minimalUser);
        var doc = buildActionDocument();
        when(repository.findByDebateId(1)).thenReturn(Optional.of(doc));
        when(repository.existsReaction(1, "arg-1", 10)).thenReturn(false);
        when(repository.save(any(DebateActionDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        var response = new ReactionResponse("arg-1",
                new ReactionResponse.UserInfo(10, null, null, null),
                "HEART", Instant.now());
        when(documentMapper.toReactionResponse(any(ReactionItem.class))).thenReturn(response);

        var result = reactionService.addReaction(1, "arg-1", 10, new ReactionRequest(ReactionType.HEART));

        assertThat(result).isNotNull();
        assertThat(result.user().userId()).isEqualTo(10);
    }

    @Test
    void addReaction_duplicateReaction_shouldThrowDuplicateReaction() {
        var userEmbed = buildUserEmbed(10);
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);
        var doc = buildActionDocument();
        when(repository.findByDebateId(1)).thenReturn(Optional.of(doc));
        when(repository.existsReaction(1, "arg-1", 10)).thenReturn(true);

        assertThatThrownBy(() -> reactionService.addReaction(1, "arg-1", 10, new ReactionRequest(ReactionType.FIRE)))
                .isInstanceOf(DuplicateReactionException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addReaction_debateNotLive_shouldThrowDebateNotLive() {
        doThrow(new DebateNotLiveException()).when(helper).requireLive(1);

        assertThatThrownBy(() -> reactionService.addReaction(1, "arg-1", 10, new ReactionRequest(ReactionType.FIRE)))
                .isInstanceOf(DebateNotLiveException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addReaction_notParticipant_shouldThrowNotParticipant() {
        doThrow(new NotParticipantException()).when(helper).requireAcceptedParticipant(1, 10);

        assertThatThrownBy(() -> reactionService.addReaction(1, "arg-1", 10, new ReactionRequest(ReactionType.FIRE)))
                .isInstanceOf(NotParticipantException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addReaction_newDocument_shouldCreateAndSave() {
        var userEmbed = buildUserEmbed(10);
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);
        when(repository.findByDebateId(1)).thenReturn(Optional.empty());
        when(repository.save(any(DebateActionDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repository.existsReaction(1, "arg-1", 10)).thenReturn(false);
        var response = new ReactionResponse("arg-1",
                new ReactionResponse.UserInfo(10, "John", "Doe", "johndoe"),
                "CLAP", Instant.now());
        when(documentMapper.toReactionResponse(any(ReactionItem.class))).thenReturn(response);

        var result = reactionService.addReaction(1, "arg-1", 10, new ReactionRequest(ReactionType.CLAP));

        assertThat(result).isNotNull();
        assertThat(result.type()).isEqualTo("CLAP");
        verify(repository, times(2)).save(any(DebateActionDocument.class));
    }
}
