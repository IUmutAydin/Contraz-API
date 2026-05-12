package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.embed.ArgumentItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.exception.error.debate.ArgumentNotFoundException;
import com.founder.debateapp.exception.error.debate.DebateNotLiveException;
import com.founder.debateapp.exception.error.debate.NotOwnerException;
import com.founder.debateapp.exception.error.debate.NotParticipantException;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateActionMongoRepository;
import com.founder.debateapp.service.document.ArgumentService;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ArgumentServiceTest {

    @Mock private DebateActionMongoRepository repository;
    @Mock private DocumentMapper documentMapper;
    @Mock private DebateDocumentHelper helper;

    @InjectMocks private ArgumentService argumentService;

    private ParticipantItem buildAcceptedParticipant() {
        return ParticipantItem.builder().participantId(100).side("FOR").role("PARTICIPANT").status("ACCEPTED").build();
    }

    private UserEmbed buildUserEmbed(Integer userId) {
        return UserEmbed.builder().userId(userId).firstName("John").lastName("Doe").userName("johndoe").build();
    }

    private ArgumentItem buildArgument(String argId, Integer userId) {
        return ArgumentItem.builder().argumentId(argId).participantId(100)
                .user(buildUserEmbed(userId)).side("FOR").content("Test argument").createdAt(Instant.now()).build();
    }

    private ArgumentResponse buildArgumentResponse(String argId, Integer userId, String content) {
        return ArgumentResponse.builder()
                .argumentId(argId).participantId(100)
                .user(new ArgumentResponse.UserInfo(userId, "John", "Doe", "johndoe"))
                .side("FOR").content(content).createdAt(Instant.now())
                .reactionCounts(Map.of())
                .build();
    }

    @Test
    void addArgument_sessionLiveAndAcceptedParticipant_shouldCreateAndReturnArgument() {
        var participant = buildAcceptedParticipant();
        when(helper.requireSideParticipant(1, 10)).thenReturn(participant);
        var userEmbed = buildUserEmbed(10);
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);
        when(repository.findByDebateId(1)).thenReturn(Optional.empty());
        when(repository.save(any(DebateActionDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        var response = buildArgumentResponse("any", 10, "My argument");
        when(documentMapper.toArgumentResponse(any(ArgumentItem.class))).thenReturn(response);

        var result = argumentService.addArgument(1, 10, new ArgumentCreateRequest("My argument"));

        assertThat(result).isNotNull();
        assertThat(result.content()).isEqualTo("My argument");
        assertThat(result.user().userId()).isEqualTo(10);
        verify(repository, times(2)).save(any(DebateActionDocument.class));
    }

    @Test
    void addArgument_profileNotFound_shouldUseMinimalUserEmbed() {
        var participant = buildAcceptedParticipant();
        when(helper.requireSideParticipant(1, 10)).thenReturn(participant);
        var minimalUser = UserEmbed.builder().userId(10).build();
        when(helper.resolveUserEmbed(10)).thenReturn(minimalUser);
        when(repository.findByDebateId(1)).thenReturn(Optional.empty());
        when(repository.save(any(DebateActionDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        var response = buildArgumentResponse("any", 10, "content without profile");
        when(documentMapper.toArgumentResponse(any(ArgumentItem.class))).thenReturn(response);

        var result = argumentService.addArgument(1, 10, new ArgumentCreateRequest("content without profile"));

        assertThat(result).isNotNull();
        assertThat(result.user().userId()).isEqualTo(10);
    }

    @Test
    void addArgument_debateNotLive_shouldThrowDebateNotLive() {
        doThrow(new DebateNotLiveException()).when(helper).requireLive(1);

        assertThatThrownBy(() -> argumentService.addArgument(1, 10, new ArgumentCreateRequest("content")))
                .isInstanceOf(DebateNotLiveException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addArgument_notAcceptedParticipant_shouldThrowNotParticipant() {
        doThrow(new NotParticipantException()).when(helper).requireSideParticipant(1, 10);

        assertThatThrownBy(() -> argumentService.addArgument(1, 10, new ArgumentCreateRequest("content")))
                .isInstanceOf(NotParticipantException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void updateArgument_ownerUpdatesContent_shouldUpdateAndReturn() {
        var existingArg = buildArgument("arg-1", 10);
        when(repository.findArgumentById(1, "arg-1")).thenReturn(Optional.of(existingArg));
        doNothing().when(repository).updateArgumentContent(eq(1), eq("arg-1"), eq("updated content"), any());
        var updatedArg = buildArgument("arg-1", 10);
        updatedArg.setContent("updated content");
        updatedArg.setUpdatedAt(Instant.now());
        when(repository.findArgumentById(1, "arg-1")).thenReturn(Optional.of(updatedArg));
        var response = ArgumentResponse.builder()
                .argumentId("arg-1").participantId(100)
                .user(new ArgumentResponse.UserInfo(10, "John", "Doe", "johndoe"))
                .side("FOR").content("updated content")
                .createdAt(existingArg.getCreatedAt()).updatedAt(Instant.now())
                .reactionCounts(Map.of())
                .build();
        when(documentMapper.toArgumentResponse(updatedArg)).thenReturn(response);

        var result = argumentService.updateArgument(1, "arg-1", 10, new ArgumentUpdateRequest("updated content"));

        assertThat(result.content()).isEqualTo("updated content");
        verify(repository).updateArgumentContent(eq(1), eq("arg-1"), eq("updated content"), any());
    }

    @Test
    void updateArgument_notOwner_shouldThrowNotOwner() {
        var otherArg = buildArgument("arg-1", 20);
        when(repository.findArgumentById(1, "arg-1")).thenReturn(Optional.of(otherArg));

        assertThatThrownBy(() -> argumentService.updateArgument(1, "arg-1", 10, new ArgumentUpdateRequest("new")))
                .isInstanceOf(NotOwnerException.class);

        verify(repository, never()).updateArgumentContent(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void updateArgument_argumentNotFound_shouldThrowArgumentNotFound() {
        when(repository.findArgumentById(1, "missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> argumentService.updateArgument(1, "missing", 10, new ArgumentUpdateRequest("new")))
                .isInstanceOf(ArgumentNotFoundException.class);

        verify(repository, never()).updateArgumentContent(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void updateArgument_debateNotLive_shouldThrowDebateNotLive() {
        doThrow(new DebateNotLiveException()).when(helper).requireLive(1);

        assertThatThrownBy(() -> argumentService.updateArgument(1, "arg-1", 10, new ArgumentUpdateRequest("new")))
                .isInstanceOf(DebateNotLiveException.class);
    }

    @Test
    void getArguments_noCursor_shouldReturnRecent() {
        var arg1 = buildArgument("a1", 10);
        var arg2 = buildArgument("a2", 20);
        when(repository.findRecentArguments(1, 101)).thenReturn(List.of(arg1, arg2));
        when(repository.findReactionCountsGroupedByArgument(1)).thenReturn(Map.of());
        var resp1 = buildArgumentResponse("a1", 10, "c1");
        var resp2 = buildArgumentResponse("a2", 20, "c2");
        when(documentMapper.toArgumentResponse(arg1, Map.of())).thenReturn(resp1);
        when(documentMapper.toArgumentResponse(arg2, Map.of())).thenReturn(resp2);
        var pageResponse = new ArgumentPageResponse(List.of(resp1, resp2), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(pageResponse);

        var result = argumentService.getArguments(1, 10, null, null, 100);

        assertThat(result.arguments()).hasSize(2);
        assertThat(result.hasOlder()).isFalse();
        assertThat(result.hasNewer()).isFalse();
    }

    @Test
    void getArguments_withCursorBefore_shouldReturnOlder() {
        var cursor = buildArgument("cursor-1", 10);
        when(repository.findArgumentById(1, "cursor-1")).thenReturn(Optional.of(cursor));
        var olderArg = buildArgument("older-1", 20);
        when(repository.findArgumentsBefore(1, cursor.getCreatedAt(), 101)).thenReturn(List.of(olderArg));
        when(repository.findReactionCountsGroupedByArgument(1)).thenReturn(Map.of());
        var olderResp = buildArgumentResponse("older-1", 20, "older content");
        when(documentMapper.toArgumentResponse(olderArg, Map.of())).thenReturn(olderResp);
        var pageResponse = new ArgumentPageResponse(List.of(olderResp), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(pageResponse);

        var result = argumentService.getArguments(1, 10, "cursor-1", "BEFORE", 100);

        assertThat(result.arguments()).hasSize(1);
    }

    @Test
    void getArguments_limitCappedAt100_shouldClampLargeLimit() {
        when(repository.findReactionCountsGroupedByArgument(1)).thenReturn(Map.of());
        when(repository.findRecentArguments(1, 101)).thenReturn(List.of());
        var emptyPage = new ArgumentPageResponse(List.of(), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(emptyPage);

        var result = argumentService.getArguments(1, 10, null, null, 999);

        assertThat(result.arguments()).isEmpty();
        verify(repository).findRecentArguments(1, 101);
    }

    @Test
    void getArguments_limitCappedAt1_shouldClampSmallLimit() {
        when(repository.findReactionCountsGroupedByArgument(1)).thenReturn(Map.of());
        when(repository.findRecentArguments(1, 2)).thenReturn(List.of());
        var emptyPage = new ArgumentPageResponse(List.of(), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(emptyPage);

        argumentService.getArguments(1, 10, null, null, 0);

        verify(repository).findRecentArguments(1, 2);
    }
}
