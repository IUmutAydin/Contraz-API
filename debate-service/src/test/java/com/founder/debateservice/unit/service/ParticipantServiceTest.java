package com.founder.debateservice.unit.service;

import com.founder.debateservice.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateservice.dto.response.debate.ParticipantContextResponse;
import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.entity.club.Club;
import com.founder.debateservice.entity.debate.*;
import com.founder.debateservice.entity.outbox.EventType;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.exception.error.club.ClubException;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.mapper.debate.DebateMapper;
import com.founder.debateservice.mapper.event.EventMapper;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.service.core.DebateServiceHelper;
import com.founder.debateservice.service.core.participant.ParticipantService;
import com.founder.debateservice.service.access.DebateBlockAccessGuard;
import com.founder.debateservice.kafka.outbox.OutboxHelper;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ParticipantServiceTest {

    @Mock private DebateParticipantRepository participantRepository;
    @Mock private DebateRepository debateRepository;
    @Mock private EventMapper eventMapper;
    @Mock private DebateMapper debateMapper;
    @Mock private OutboxHelper outboxHelper;
    @Mock private DebateServiceHelper helper;
    @Mock private UserProfileCacheService userProfileCacheService;
    @Mock private DebateBlockAccessGuard blockAccessGuard;

    @InjectMocks private ParticipantService participantService;

    private Debate buildDebate(Integer id, Integer creatorId, DebateVisibility visibility, int maxParticipants) {
        return Debate.builder()
                .id(id).creatorId(creatorId).title("Debate")
                .status(DebateStatus.DRAFT).visibility(visibility)
                .maxParticipants(maxParticipants).build();
    }

    private DebateParticipant buildParticipant(Integer id, Integer debateId, Integer userId,
                                                 ParticipantSide side, ParticipantRole role, ParticipantStatus status) {
        return DebateParticipant.builder()
                .id(id).debate(Debate.builder().id(debateId).title("d").build())
                .userId(userId).side(side).role(role).status(status).build();
    }

    private ParticipantResponse buildParticipantResponse(Integer id, Integer userId, String side, String role, String status) {
        return new ParticipantResponse(id, new ParticipantResponse.UserInfo(userId, "John", "Doe", "johndoe", null), side, role, status);
    }

    private void stubSaveWithId(DebateParticipant participant, Integer id) {
        when(participantRepository.save(any(DebateParticipant.class))).thenAnswer(inv -> {
            var p = inv.getArgument(0, DebateParticipant.class);
            ReflectionTestUtils.setField(p, "id", id);
            return p;
        });
    }

    private CachedUserProfileDocument stubUserProfile(Integer userId) {
        var profile = CachedUserProfileDocument.builder()
                .userId(userId)
                .firstName("Jane")
                .lastName("Doe")
                .username("janedoe")
                .profilePictureId("picture-" + userId)
                .build();
        when(userProfileCacheService.getOrLoad(userId)).thenReturn(profile);
        return profile;
    }

    private DebateParticipant stubChangeSide(Debate debate, ParticipantSide currentSide) {
        when(debateRepository.findByIdAndDeletedFalseForUpdate(debate.getId())).thenReturn(Optional.of(debate));
        var participant = buildParticipant(1, debate.getId(), 20, currentSide,
                ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(debate.getId(), 20)).thenReturn(Optional.of(participant));
        return participant;
    }

    private void stubChangeSideResponse(DebateParticipant participant) {
        when(debateMapper.toParticipantResponse(participant)).thenAnswer(invocation -> {
            var mappedParticipant = invocation.getArgument(0, DebateParticipant.class);
            var side = mappedParticipant.getSide() == null ? null : mappedParticipant.getSide().name();
            return buildParticipantResponse(1, 20, side, "PARTICIPANT", "ACCEPTED");
        });
    }

    @Test
    void findCurrentParticipant_activeDebateWithParticipant_shouldReturnMappedContext() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        var participant = buildParticipant(2, 1, 20, ParticipantSide.FOR, ParticipantRole.MODERATOR, ParticipantStatus.INVITED);
        var context = new ParticipantContextResponse(ParticipantStatus.INVITED, ParticipantRole.MODERATOR, ParticipantSide.FOR);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(participant));
        when(debateMapper.toParticipantContextResponse(participant)).thenReturn(context);

        var result = participantService.findCurrentParticipant(1, 20);

        assertThat(result).contains(context);
        var order = inOrder(helper, participantRepository, debateMapper);
        order.verify(helper).findActiveById(1);
        order.verify(participantRepository).findByDebateIdAndUserId(1, 20);
        order.verify(debateMapper).toParticipantContextResponse(participant);
    }

    @Test
    void findCurrentParticipant_activeDebateWithoutParticipant_shouldReturnEmpty() {
        when(helper.findActiveById(1)).thenReturn(buildDebate(1, 10, DebateVisibility.PUBLIC, 10));
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.empty());

        var result = participantService.findCurrentParticipant(1, 20);

        assertThat(result).isEmpty();
        verifyNoInteractions(debateMapper);
    }

    @Test
    void findCurrentParticipant_missingDebate_shouldNotQueryParticipants() {
        when(helper.findActiveById(1)).thenThrow(new DebateException(DEBATE_NOT_FOUND));

        assertThatThrownBy(() -> participantService.findCurrentParticipant(1, 20))
                .isInstanceOf(DebateException.class);

        verifyNoInteractions(participantRepository, debateMapper);
    }

    @Test
    void join_publicDebate_newUser_shouldAutoAcceptAsObserver() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        var profile = CachedUserProfileDocument.builder()
                .userId(20)
                .profilePictureId("picture-20")
                .build();
        var event = new ParticipantJoinedEvent(
                1, 1, 20, null, null, null, "picture-20",
                "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.empty());
        when(userProfileCacheService.getOrLoad(20)).thenReturn(profile);
        when(eventMapper.toParticipantJoinedEvent(any(DebateParticipant.class), eq(profile))).thenReturn(event);
        stubSaveWithId(null, 1);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED"));

        var result = participantService.join(1, 20);

        assertThat(result.status()).isEqualTo("ACCEPTED");
        assertThat(result.side()).isEqualTo("OBSERVER");
        verify(userProfileCacheService).getOrLoad(20);
        verify(participantRepository).findByDebateIdAndUserIdForUpdate(1, 20);
        verify(eventMapper).toParticipantJoinedEvent(any(DebateParticipant.class), eq(profile));
        verify(outboxHelper).saveOutbox("1", "debate", EventType.PARTICIPANT_JOINED, event);
    }

    @Test
    void join_inviteOnlyDebate_newUser_shouldSetJoinRequested() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.empty());
        stubSaveWithId(null, 1);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED"));

        var result = participantService.join(1, 20);

        assertThat(result.status()).isEqualTo("JOIN_REQUESTED");
        assertThat(result.side()).isEqualTo("OBSERVER");
    }

    @Test
    void join_kickedClubMember_shouldCreateJoinRequest() {
        var debate = buildDebate(1, 10, DebateVisibility.CLUB, 10);
        debate.setClub(Club.builder().id(50).build());
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        when(helper.findAcceptedClub(50, 20)).thenReturn(Optional.empty());
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.empty());
        stubSaveWithId(null, 1);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED"));

        var result = participantService.join(1, 20);

        assertThat(result.status()).isEqualTo("JOIN_REQUESTED");
        verify(helper).findAcceptedClub(50, 20);
    }

    @Test
    void join_alreadyAcceptedParticipant_returnsCurrentParticipantWithoutRepeatingSideEffects() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var existing = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        var response = buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(existing));
        when(debateMapper.toParticipantResponse(existing)).thenReturn(response);

        assertThat(participantService.join(1, 20)).isEqualTo(response);

        verify(helper, never()).checkJoinableStatus(debate);
        verify(participantRepository, never()).save(any(DebateParticipant.class));
        verifyNoInteractions(userProfileCacheService, eventMapper, outboxHelper);
    }

    @Test
    void join_existingJoinRequest_returnsCurrentParticipantWithoutRepeatingSideEffects() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var pending = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.JOIN_REQUESTED);
        var response = buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED");
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(pending));
        when(debateMapper.toParticipantResponse(pending)).thenReturn(response);

        assertThat(participantService.join(1, 20)).isEqualTo(response);

        verify(participantRepository, never()).save(any(DebateParticipant.class));
        verifyNoInteractions(userProfileCacheService, eventMapper, outboxHelper);
    }

    @Test
    void join_kickedUser_rejoin_shouldThrowKickedParticipant() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var kicked = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.KICKED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(kicked));
        assertThatThrownBy(() -> participantService.join(1, 20))
                .isInstanceOf(ParticipantException.class);
        verifyNoInteractions(userProfileCacheService, eventMapper, outboxHelper, debateMapper);
    }

    @Test
    void join_leftParticipant_publicDebate_shouldRejoinAsParticipantObserver() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.FOR,
                ParticipantRole.PARTICIPANT, ParticipantStatus.LEFT);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));
        when(debateMapper.toParticipantResponse(participant))
                .thenReturn(buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED"));

        var result = participantService.join(1, 20);

        assertThat(result.status()).isEqualTo("ACCEPTED");
        assertThat(result.side()).isEqualTo("OBSERVER");
        assertThat(result.role()).isEqualTo("PARTICIPANT");
        assertThat(participant.getStatus()).isEqualTo(ParticipantStatus.ACCEPTED);
        assertThat(participant.getSide()).isEqualTo(ParticipantSide.OBSERVER);
        assertThat(participant.getRole()).isEqualTo(ParticipantRole.PARTICIPANT);
    }

    @Test
    void join_creatorAfterLeave_privateDebate_shouldAcceptAsCreator() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var creator = buildParticipant(1, 1, 10, ParticipantSide.FOR,
                ParticipantRole.CREATOR, ParticipantStatus.LEFT);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 10)).thenReturn(Optional.of(creator));
        when(debateMapper.toParticipantResponse(creator))
                .thenReturn(buildParticipantResponse(1, 10, "OBSERVER", "CREATOR", "ACCEPTED"));

        var result = participantService.join(1, 10);

        assertThat(result.status()).isEqualTo("ACCEPTED");
        assertThat(result.side()).isEqualTo("OBSERVER");
        assertThat(result.role()).isEqualTo("CREATOR");
        assertThat(creator.getStatus()).isEqualTo(ParticipantStatus.ACCEPTED);
        assertThat(creator.getSide()).isEqualTo(ParticipantSide.OBSERVER);
        assertThat(creator.getRole()).isEqualTo(ParticipantRole.CREATOR);
        verify(outboxHelper).saveOutbox("1", "debate", EventType.PARTICIPANT_JOINED, null);
    }

    @Test
    void join_completedDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        debate.setStatus(DebateStatus.COMPLETED);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        doThrow(new ParticipantException(PARTICIPANT_STATE_INVALID))
                .when(helper).checkJoinableStatus(debate);

        assertThatThrownBy(() -> participantService.join(1, 20))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void join_debateNotFound_shouldThrowDebateNotFound() {
        when(helper.findActiveByIdForUpdate(99)).thenThrow(new DebateException(DEBATE_NOT_FOUND));

        assertThatThrownBy(() -> participantService.join(99, 20))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void invite_byCreator_shouldCreateInvitedParticipant() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.empty());
        stubSaveWithId(null, 5);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                buildParticipantResponse(5, 20, "OBSERVER", "PARTICIPANT", "INVITED"));

        var result = participantService.invite(1, 10, new ParticipantInviteRequest(20));

        assertThat(result.status()).isEqualTo("INVITED");
        assertThat(result.user().userId()).isEqualTo(20);
        assertThat(result.side()).isEqualTo("OBSERVER");
    }

    @Test
    void invite_acceptedParticipant_shouldThrowAlreadyParticipant() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        var participant = buildParticipant(5, 1, 20, ParticipantSide.FOR,
                ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> participantService.invite(1, 10, new ParticipantInviteRequest(20)))
                .isInstanceOf(ParticipantException.class)
                .hasMessage("Participant is already in this debate");

        verify(participantRepository, never()).save(any());
        verifyNoInteractions(eventMapper, outboxHelper, debateMapper);
    }

    @Test
    void invite_kickedParticipant_shouldThrowKickedParticipant() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        var participant = buildParticipant(5, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.KICKED);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> participantService.invite(1, 10, new ParticipantInviteRequest(20)))
                .isInstanceOf(ParticipantException.class);

        verify(participantRepository, never()).save(any());
        verifyNoInteractions(eventMapper, outboxHelper, debateMapper);
    }

    @Test
    void invite_blockedTarget_shouldThrowUserCannotBeInvited() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(blockAccessGuard).ensureInviteAllowed(10, 10);
        doThrow(new ParticipantException(INVITATION_NOT_ALLOWED))
                .when(blockAccessGuard).ensureInviteAllowed(20, 10);

        assertThatThrownBy(() -> participantService.invite(1, 10, new ParticipantInviteRequest(20)))
                .isInstanceOf(ParticipantException.class)
                .hasMessage("User cannot be invited to this debate");

        verifyNoInteractions(participantRepository, eventMapper, outboxHelper, debateMapper);
    }

    @ParameterizedTest
    @EnumSource(value = ParticipantStatus.class, names = {
            "INVITED", "JOIN_REQUESTED", "DECLINED", "LEFT"
    })
    void invite_existingNonAcceptedParticipant_shouldReuseRowAndSetInvited(ParticipantStatus currentStatus) {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        var participant = buildParticipant(5, 1, 20, ParticipantSide.AGAINST,
                ParticipantRole.MODERATOR, currentStatus);
        var responseSide = currentStatus == ParticipantStatus.INVITED ? "AGAINST" : "OBSERVER";
        var responseRole = currentStatus == ParticipantStatus.INVITED ? "MODERATOR" : "PARTICIPANT";
        var profile = CachedUserProfileDocument.builder()
                .userId(20)
                .firstName("John")
                .lastName("Doe")
                .username("johndoe")
                .profilePictureId("picture-20")
                .build();
        when(helper.findActiveById(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));
        if (currentStatus != ParticipantStatus.INVITED) {
            when(userProfileCacheService.getOrLoad(20)).thenReturn(profile);
        }
        when(debateMapper.toParticipantResponse(participant)).thenReturn(
                buildParticipantResponse(5, 20, responseSide, responseRole, "INVITED"));

        var result = participantService.invite(1, 10, new ParticipantInviteRequest(20));

        assertThat(participant.getId()).isEqualTo(5);
        assertThat(participant.getStatus()).isEqualTo(ParticipantStatus.INVITED);
        assertThat(result.id()).isEqualTo(5);
        if (currentStatus == ParticipantStatus.INVITED) {
            assertThat(participant.getSide()).isEqualTo(ParticipantSide.AGAINST);
            assertThat(participant.getRole()).isEqualTo(ParticipantRole.MODERATOR);
            verify(participantRepository, never()).save(any());
            verifyNoInteractions(userProfileCacheService, eventMapper, outboxHelper);
            return;
        }
        assertThat(participant.getSide()).isEqualTo(ParticipantSide.OBSERVER);
        assertThat(participant.getRole()).isEqualTo(ParticipantRole.PARTICIPANT);
        verify(participantRepository).save(participant);
        verify(eventMapper).toParticipantInvitedEvent(participant, profile);
        verify(outboxHelper).saveOutbox("1", "debate", EventType.PARTICIPANT_INVITED, null);
    }

    @Test
    void invite_notCreatorOrModerator_shouldThrowNotCreatorOrModerator() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateException(MANAGEMENT_PERMISSION_REQUIRED)).when(helper).checkCreatorOrModerator(debate, 99);

        assertThatThrownBy(() -> participantService.invite(1, 99, new ParticipantInviteRequest(20)))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void accept_invitedParticipant_shouldSetAccepted() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));
        when(participantRepository.save(any())).thenReturn(participant);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED"));

        var result = participantService.accept(1, 20);

        assertThat(result.status()).isEqualTo("ACCEPTED");
        verify(outboxHelper).saveOutbox(anyString(), eq("debate"),
                eq(com.founder.debateservice.entity.outbox.EventType.PARTICIPANT_ACCEPTED), any());
    }

    @Test
    void accept_debateLockAcquiredBeforeParticipantLock() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));

        participantService.accept(1, 20);

        var order = inOrder(helper, participantRepository);
        order.verify(helper).findActiveByIdForUpdate(1);
        order.verify(participantRepository).findByDebateIdAndUserIdForUpdate(1, 20);
    }

    @Test
    void accept_alreadyAcceptedParticipant_returnsCurrentParticipantWithoutRepeatingSideEffects() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        var response = buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));
        when(debateMapper.toParticipantResponse(participant)).thenReturn(response);

        assertThat(participantService.accept(1, 20)).isEqualTo(response);

        verify(participantRepository, never()).save(any(DebateParticipant.class));
        verifyNoInteractions(blockAccessGuard, userProfileCacheService, eventMapper, outboxHelper);
    }

    @Test
    void accept_notInvited_shouldThrowInvalidStatus() {
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.JOIN_REQUESTED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> participantService.accept(1, 20))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void accept_noParticipant_shouldThrowNotParticipant() {
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> participantService.accept(1, 20))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void approve_joinRequestedByCreator_shouldSetAccepted() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.JOIN_REQUESTED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));
        when(participantRepository.save(any())).thenReturn(participant);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED"));

        var result = participantService.approve(1, 20, 10);

        assertThat(result.status()).isEqualTo("ACCEPTED");
    }

    @Test
    void approve_alreadyAcceptedParticipant_returnsCurrentParticipantWithoutRepeatingSideEffects() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        var response = buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));
        when(debateMapper.toParticipantResponse(participant)).thenReturn(response);

        assertThat(participantService.approve(1, 20, 10)).isEqualTo(response);

        verify(participantRepository, never()).save(any(DebateParticipant.class));
        verifyNoInteractions(userProfileCacheService, eventMapper, outboxHelper);
    }

    @Test
    void approve_notJoinRequested_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> participantService.approve(1, 20, 10))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void decline_invitedParticipant_shouldSetDeclined() {
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));

        participantService.decline(1, 20);

        assertThat(participant.getStatus()).isEqualTo(ParticipantStatus.DECLINED);
        verify(participantRepository).save(participant);
    }

    @Test
    void decline_alreadyDeclinedInvitationDoesNothing() {
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.DECLINED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));

        participantService.decline(1, 20);

        verify(participantRepository, never()).save(any(DebateParticipant.class));
        verifyNoInteractions(outboxHelper, eventMapper, userProfileCacheService);
    }

    @Test
    void decline_acceptedParticipant_shouldRejectAndPublishNoEvent() {
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> participantService.decline(1, 20))
                .isInstanceOf(ParticipantException.class);

        verify(participantRepository, never()).save(any());
        verifyNoInteractions(outboxHelper, eventMapper, userProfileCacheService);
    }

    @Test
    void leave_participant_shouldSetLeft() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        debate.setStatus(DebateStatus.LIVE);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        var profile = stubUserProfile(20);
        when(debateRepository.findByIdAndDeletedFalseForUpdate(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));

        participantService.leave(1, 20);

        assertThat(participant.getStatus()).isEqualTo(ParticipantStatus.LEFT);
        assertThat(participant.getSide()).isEqualTo(ParticipantSide.OBSERVER);
        verify(outboxHelper).saveOutbox(anyString(), eq("debate"),
                eq(com.founder.debateservice.entity.outbox.EventType.PARTICIPANT_LEFT), any());
        verify(userProfileCacheService).getOrLoad(20);
        verify(eventMapper).toParticipantLeftEvent(participant, profile);
    }

    @Test
    void leave_moderator_shouldStripModeratorRole() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        debate.setStatus(DebateStatus.LIVE);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.MODERATOR, ParticipantStatus.ACCEPTED);
        stubUserProfile(20);
        when(debateRepository.findByIdAndDeletedFalseForUpdate(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));

        participantService.leave(1, 20);

        assertThat(participant.getStatus()).isEqualTo(ParticipantStatus.LEFT);
        assertThat(participant.getRole()).isEqualTo(ParticipantRole.PARTICIPANT);
        assertThat(participant.getSide()).isEqualTo(ParticipantSide.OBSERVER);
    }

    @Test
    void leave_creator_shouldSetLeftAndPreserveCreatorRole() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        debate.setStatus(DebateStatus.SCHEDULED);
        var participant = buildParticipant(1, 1, 10, ParticipantSide.FOR, ParticipantRole.CREATOR, ParticipantStatus.ACCEPTED);
        stubUserProfile(10);
        when(debateRepository.findByIdAndDeletedFalseForUpdate(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 10)).thenReturn(Optional.of(participant));

        participantService.leave(1, 10);

        assertThat(participant.getStatus()).isEqualTo(ParticipantStatus.LEFT);
        assertThat(participant.getRole()).isEqualTo(ParticipantRole.CREATOR);
        assertThat(participant.getSide()).isEqualTo(ParticipantSide.OBSERVER);
        verify(outboxHelper).saveOutbox(anyString(), eq("debate"),
                eq(com.founder.debateservice.entity.outbox.EventType.PARTICIPANT_LEFT), any());
    }

    @Test
    void leave_terminalDebate_shouldKeepParticipantAccepted() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        debate.setStatus(DebateStatus.COMPLETED);
        when(debateRepository.findByIdAndDeletedFalseForUpdate(1)).thenReturn(Optional.of(debate));

        participantService.leave(1, 20);

        verifyNoInteractions(participantRepository, outboxHelper, eventMapper);
    }

    @Test
    void leave_draftDebate_shouldKeepParticipantAccepted() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalseForUpdate(1)).thenReturn(Optional.of(debate));

        participantService.leave(1, 20);

        verify(participantRepository, never()).save(any());
        verifyNoInteractions(outboxHelper, eventMapper);
    }

    @Test
    void kick_byModerator_shouldSetKicked() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        var target = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        stubUserProfile(20);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(target));

        participantService.kick(1, 20, 10);

        assertThat(target.getStatus()).isEqualTo(ParticipantStatus.KICKED);
        assertThat(target.getSide()).isEqualTo(ParticipantSide.OBSERVER);
    }

    @Test
    void kick_moderator_shouldStripRole() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        var target = buildParticipant(1, 1, 20, null, ParticipantRole.MODERATOR, ParticipantStatus.ACCEPTED);
        stubUserProfile(20);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(target));

        participantService.kick(1, 20, 10);

        assertThat(target.getStatus()).isEqualTo(ParticipantStatus.KICKED);
        assertThat(target.getRole()).isEqualTo(ParticipantRole.PARTICIPANT);
        assertThat(target.getSide()).isEqualTo(ParticipantSide.OBSERVER);
    }

    @Test
    void kick_invitedParticipant_shouldRejectAndPublishNoEvent() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        var target = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> participantService.kick(1, 20, 10))
                .isInstanceOf(ParticipantException.class);

        verify(participantRepository, never()).save(any());
        verifyNoInteractions(outboxHelper, eventMapper, userProfileCacheService);
    }

    @Test
    void kick_creator_shouldThrowCreatorRoleCannotBeRemoved() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        var creator = buildParticipant(1, 1, 10, null, ParticipantRole.CREATOR, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 10)).thenReturn(Optional.of(creator));

        assertThatThrownBy(() -> participantService.kick(1, 10, 30))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void unkick_byModerator_kickedParticipant_shouldSetLeftAndPublishEvent() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        var target = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.KICKED);
        var profile = stubUserProfile(20);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(target));
        var event = new com.founder.debateservice.event.participant.ParticipantUnkickedEvent(
                1, 1, 20, "Jane", "Doe", "janedoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "LEFT");
        when(eventMapper.toParticipantUnkickedEvent(target, profile)).thenReturn(event);

        participantService.unkickParticipant(1, 20, 10);

        assertThat(target.getStatus()).isEqualTo(ParticipantStatus.LEFT);
        assertThat(target.getSide()).isEqualTo(ParticipantSide.OBSERVER);
        verify(participantRepository).save(target);
        verify(outboxHelper).saveOutbox("1", "debate", EventType.PARTICIPANT_UNKICKED, event);
        verify(userProfileCacheService).getOrLoad(20);
        verify(eventMapper).toParticipantUnkickedEvent(target, profile);
    }

    @Test
    void unkick_nonKickedParticipant_shouldThrowParticipantNotKicked() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        var target = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.LEFT);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> participantService.unkickParticipant(1, 20, 10))
                .isInstanceOf(ParticipantException.class);

        verify(participantRepository, never()).save(any());
        verifyNoInteractions(outboxHelper, eventMapper);
    }

    @Test
    void unkick_unauthorizedUser_shouldThrowNotCreatorOrModerator() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateException(MANAGEMENT_PERMISSION_REQUIRED))
                .when(helper).checkCreatorOrModerator(debate, 30);

        assertThatThrownBy(() -> participantService.unkickParticipant(1, 20, 30))
                .isInstanceOf(DebateException.class);

        verifyNoInteractions(participantRepository, outboxHelper, eventMapper);
    }

    @Test
    void assignModerator_byCreator_acceptedParticipant_shouldSetModerator() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        var target = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(target));
        when(participantRepository.save(any())).thenReturn(target);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                buildParticipantResponse(1, 20, "FOR", "MODERATOR", "ACCEPTED"));

        var result = participantService.assignModerator(1, 20, 10);

        assertThat(target.getRole()).isEqualTo(ParticipantRole.MODERATOR);
        assertThat(result).isNotNull();
    }

    @Test
    void assignModerator_existingModerator_shouldNotPublishDuplicateEvent() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        var target = buildParticipant(1, 1, 20, ParticipantSide.FOR,
                ParticipantRole.MODERATOR, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(target));
        when(debateMapper.toParticipantResponse(target)).thenReturn(
                buildParticipantResponse(1, 20, "FOR", "MODERATOR", "ACCEPTED"));

        var result = participantService.assignModerator(1, 20, 10);

        assertThat(result.role()).isEqualTo("MODERATOR");
        verify(participantRepository, never()).save(any());
        verifyNoInteractions(outboxHelper, eventMapper, userProfileCacheService);
    }

    @Test
    void assignModerator_notAccepted_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        var target = buildParticipant(1, 1, 20, null, ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> participantService.assignModerator(1, 20, 10))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void removeModerator_byCreator_shouldSetParticipant() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        var target = buildParticipant(1, 1, 20, null, ParticipantRole.MODERATOR, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(target));
        when(participantRepository.save(any())).thenReturn(target);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED"));

        participantService.removeModerator(1, 20, 10);

        assertThat(target.getRole()).isEqualTo(ParticipantRole.PARTICIPANT);
    }

    @Test
    void removeModerator_notModerator_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(helper.findActiveById(1)).thenReturn(debate);
        var target = buildParticipant(1, 1, 20, null, ParticipantRole.CREATOR, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> participantService.removeModerator(1, 20, 10))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void removeModerator_alreadyParticipantReturnsCurrentParticipantWithoutRepeatingSideEffects() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        var response = buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(helper.findActiveById(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));
        when(debateMapper.toParticipantResponse(participant)).thenReturn(response);

        assertThat(participantService.removeModerator(1, 20, 10)).isEqualTo(response);

        verify(participantRepository, never()).save(any(DebateParticipant.class));
        verifyNoInteractions(userProfileCacheService, eventMapper, outboxHelper);
    }

    @Test
    void changeSide_fullDebateSideToSide_shouldChangeWithoutCapacityCheck() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        var target = stubChangeSide(debate, ParticipantSide.FOR);
        var profile = stubUserProfile(20);
        stubChangeSideResponse(target);

        var result = participantService.changeSide(1, 20, 10, ParticipantSide.AGAINST);

        assertThat(target.getSide()).isEqualTo(ParticipantSide.AGAINST);
        assertThat(result.side()).isEqualTo("AGAINST");
        verify(debateRepository).findByIdAndDeletedFalseForUpdate(1);
        verify(helper, never()).checkDebaterCapacity(any());
        verify(participantRepository).save(target);
        verify(userProfileCacheService).getOrLoad(20);
        verify(eventMapper).toParticipantSideChangedEvent(target, profile, ParticipantSide.FOR);
        verify(outboxHelper).saveOutbox(anyString(), eq("debate"),
                eq(EventType.PARTICIPANT_SIDE_CHANGED), any());
    }

    @Test
    void changeSide_observerToSide_shouldCaptureObserverAndCheckDebaterCapacity() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        var target = stubChangeSide(debate, ParticipantSide.OBSERVER);
        var profile = stubUserProfile(20);
        stubChangeSideResponse(target);

        var result = participantService.changeSide(1, 20, 10, ParticipantSide.FOR);

        assertThat(target.getSide()).isEqualTo(ParticipantSide.FOR);
        assertThat(result.side()).isEqualTo("FOR");
        verify(helper).checkDebaterCapacity(debate);
        verify(userProfileCacheService).getOrLoad(20);
        verify(eventMapper).toParticipantSideChangedEvent(target, profile, ParticipantSide.OBSERVER);
        verify(outboxHelper).saveOutbox(anyString(), eq("debate"),
                eq(EventType.PARTICIPANT_SIDE_CHANGED), any());
    }

    @Test
    void changeSide_debaterCapacityReached_observerToSide_shouldRejectAndKeepObserver() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        var target = stubChangeSide(debate, ParticipantSide.OBSERVER);
        doThrow(new DebateException(DEBATE_DEBATER_CAPACITY_REACHED)).when(helper).checkDebaterCapacity(debate);

        assertThatThrownBy(() -> participantService.changeSide(1, 20, 10, ParticipantSide.FOR))
                .isInstanceOf(DebateException.class);

        assertThat(target.getSide()).isEqualTo(ParticipantSide.OBSERVER);
        verify(debateRepository).findByIdAndDeletedFalseForUpdate(1);
        verify(helper).checkDebaterCapacity(debate);
        verify(participantRepository, never()).save(any());
        verifyNoInteractions(outboxHelper, eventMapper);
    }

    @Test
    void changeSide_debaterCapacityReachedNullSideToSide_shouldRejectAndKeepNullSide() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        var target = stubChangeSide(debate, null);
        doThrow(new DebateException(DEBATE_DEBATER_CAPACITY_REACHED)).when(helper).checkDebaterCapacity(debate);

        assertThatThrownBy(() -> participantService.changeSide(1, 20, 10, ParticipantSide.AGAINST))
                .isInstanceOf(DebateException.class);

        assertThat(target.getSide()).isNull();
        verify(debateRepository).findByIdAndDeletedFalseForUpdate(1);
        verify(helper).checkDebaterCapacity(debate);
        verify(participantRepository, never()).save(any());
        verifyNoInteractions(outboxHelper, eventMapper);
    }

    @Test
    void changeSide_fullDebateSideToObserver_shouldReleaseCapacityWithoutCapacityCheck() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        var target = stubChangeSide(debate, ParticipantSide.FOR);
        var profile = stubUserProfile(20);
        stubChangeSideResponse(target);

        var result = participantService.changeSide(1, 20, 10, ParticipantSide.OBSERVER);

        assertThat(target.getSide()).isEqualTo(ParticipantSide.OBSERVER);
        assertThat(result.side()).isEqualTo("OBSERVER");
        verify(debateRepository).findByIdAndDeletedFalseForUpdate(1);
        verify(helper, never()).checkDebaterCapacity(any());
        verify(participantRepository).save(target);
        verify(userProfileCacheService).getOrLoad(20);
        verify(eventMapper).toParticipantSideChangedEvent(target, profile, ParticipantSide.FOR);
        verify(outboxHelper).saveOutbox(anyString(), eq("debate"),
                eq(EventType.PARTICIPANT_SIDE_CHANGED), any());
    }

    @Test
    void changeSide_sameSide_shouldReturnWithoutSavingOrPublishing() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        var target = stubChangeSide(debate, ParticipantSide.FOR);
        stubChangeSideResponse(target);

        var result = participantService.changeSide(1, 20, 10, ParticipantSide.FOR);

        assertThat(target.getSide()).isEqualTo(ParticipantSide.FOR);
        assertThat(result.side()).isEqualTo("FOR");
        verify(debateRepository).findByIdAndDeletedFalseForUpdate(1);
        verify(helper, never()).checkDebaterCapacity(any());
        verify(participantRepository, never()).save(any());
        verifyNoInteractions(outboxHelper, eventMapper);
    }

    @Test
    void join_roomFull_nonCreator_shouldThrowDebateCapacityReached() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.empty());
        doThrow(new DebateException(DEBATE_CAPACITY_REACHED)).when(helper).checkRoomCapacity(debate);

        assertThatThrownBy(() -> participantService.join(1, 20))
                .isInstanceOf(DebateException.class);

        verify(participantRepository, never()).save(any(DebateParticipant.class));
        verifyNoInteractions(outboxHelper, eventMapper, debateMapper);
    }

    @Test
    void join_roomFull_creator_shouldEnterWithoutCapacityCheck() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var creator = buildParticipant(3, 1, 10, ParticipantSide.OBSERVER, ParticipantRole.CREATOR, ParticipantStatus.LEFT);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 10)).thenReturn(Optional.of(creator));
        stubSaveWithId(creator, 3);
        when(debateMapper.toParticipantResponse(creator)).thenReturn(
                buildParticipantResponse(3, 10, "OBSERVER", "CREATOR", "ACCEPTED"));

        var result = participantService.join(1, 10);

        assertThat(result.status()).isEqualTo("ACCEPTED");
        verify(helper, never()).checkRoomCapacity(any());
        verify(outboxHelper).saveOutbox(anyString(), eq("debate"), eq(EventType.PARTICIPANT_JOINED), any());
    }

    @Test
    void join_existingJoinRequest_roomFull_shouldNotCheckRoomCapacity() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var pending = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.JOIN_REQUESTED);
        var response = buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED");
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(pending));
        when(debateMapper.toParticipantResponse(pending)).thenReturn(response);

        assertThat(participantService.join(1, 20)).isEqualTo(response);

        verify(helper, never()).checkRoomCapacity(any());
        verify(participantRepository, never()).save(any(DebateParticipant.class));
        verifyNoInteractions(outboxHelper, eventMapper);
    }

    @Test
    void join_inviteOnlyDebate_roomFull_joinRequestNeverChecksCapacity() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 2);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.empty());
        stubSaveWithId(null, 1);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED"));

        var result = participantService.join(1, 20);

        assertThat(result.status()).isEqualTo("JOIN_REQUESTED");
        verify(helper, never()).checkRoomCapacity(any());
    }

    @Test
    void accept_roomFull_shouldThrowDebateCapacityReached() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 2);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));
        doThrow(new DebateException(DEBATE_CAPACITY_REACHED)).when(helper).checkRoomCapacity(debate);

        assertThatThrownBy(() -> participantService.accept(1, 20))
                .isInstanceOf(DebateException.class);

        assertThat(participant.getStatus()).isEqualTo(ParticipantStatus.INVITED);
        verify(participantRepository, never()).save(any(DebateParticipant.class));
        verifyNoInteractions(outboxHelper, eventMapper, debateMapper);
    }

    @Test
    void approve_roomFull_shouldThrowDebateCapacityReached() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 2);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.JOIN_REQUESTED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));
        doThrow(new DebateException(DEBATE_CAPACITY_REACHED)).when(helper).checkRoomCapacity(debate);

        assertThatThrownBy(() -> participantService.approve(1, 20, 10))
                .isInstanceOf(DebateException.class);

        assertThat(participant.getStatus()).isEqualTo(ParticipantStatus.JOIN_REQUESTED);
        verify(participantRepository, never()).save(any(DebateParticipant.class));
        verifyNoInteractions(outboxHelper, eventMapper, debateMapper);
    }

    @Test
    void accept_roomNotFull_shouldCheckCapacityBeforeAccepting() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(helper.findActiveByIdForUpdate(1)).thenReturn(debate);
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER,
                ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(1, 20)).thenReturn(Optional.of(participant));
        stubSaveWithId(participant, 1);
        when(debateMapper.toParticipantResponse(participant)).thenReturn(
                buildParticipantResponse(1, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED"));

        var result = participantService.accept(1, 20);

        assertThat(result.status()).isEqualTo("ACCEPTED");
        var order = inOrder(helper, participantRepository);
        order.verify(helper).checkRoomCapacity(debate);
        order.verify(participantRepository).save(participant);
    }
}
