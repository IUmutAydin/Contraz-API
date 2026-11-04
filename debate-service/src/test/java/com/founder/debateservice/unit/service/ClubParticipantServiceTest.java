package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.entity.club.Club;
import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.DebateStatus;
import com.founder.debateservice.entity.debate.DebateVisibility;
import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.outbox.EventType;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.mapper.debate.DebateMapper;
import com.founder.debateservice.mapper.event.EventMapper;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.service.access.DebateBlockAccessGuard;
import com.founder.debateservice.service.core.DebateServiceHelper;
import com.founder.debateservice.service.core.participant.ParticipantService;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import com.founder.debateservice.kafka.outbox.OutboxHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClubParticipantServiceTest {

    private static final Integer DEBATE_ID = 1;
    private static final Integer CREATOR_ID = 10;
    private static final Integer USER_ID = 20;
    private static final Integer CLUB_ID = 50;

    @Mock
    private DebateParticipantRepository participantRepository;
    @Mock
    private EventMapper eventMapper;
    @Mock
    private DebateMapper debateMapper;
    @Mock
    private OutboxHelper outboxHelper;
    @Mock
    private DebateServiceHelper helper;
    @Mock
    private UserProfileCacheService userProfileCacheService;
    @Mock
    private DebateBlockAccessGuard blockAccessGuard;

    @InjectMocks
    private ParticipantService participantService;

    @Test
    void join_acceptedClubMember_isAcceptedImmediately() {
        var debate = clubDebate();
        when(helper.findActiveByIdForUpdate(DEBATE_ID)).thenReturn(debate);
        when(helper.findAcceptedClub(CLUB_ID, USER_ID)).thenReturn(Optional.of(Club.builder().id(CLUB_ID).build()));
        when(participantRepository.findByDebateIdAndUserIdForUpdate(DEBATE_ID, USER_ID)).thenReturn(Optional.empty());
        when(participantRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(userProfileCacheService.getOrLoad(USER_ID)).thenReturn(CachedUserProfileDocument.builder().userId(USER_ID).build());
        when(debateMapper.toParticipantResponse(any())).thenReturn(response("ACCEPTED"));

        var result = participantService.join(DEBATE_ID, USER_ID);

        assertThat(result.status()).isEqualTo("ACCEPTED");
        verify(helper).findAcceptedClub(CLUB_ID, USER_ID);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(DEBATE_ID)), eq("debate"),
                eq(EventType.PARTICIPANT_JOINED), any());
    }

    @Test
    void join_kickedClubMember_becomesJoinRequestedInsteadOfBeingBlocked() {
        var debate = clubDebate();
        when(helper.findActiveByIdForUpdate(DEBATE_ID)).thenReturn(debate);
        when(helper.findAcceptedClub(CLUB_ID, USER_ID)).thenReturn(Optional.empty());
        when(participantRepository.findByDebateIdAndUserIdForUpdate(DEBATE_ID, USER_ID)).thenReturn(Optional.empty());
        when(participantRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(userProfileCacheService.getOrLoad(USER_ID)).thenReturn(CachedUserProfileDocument.builder().build());
        when(debateMapper.toParticipantResponse(any())).thenReturn(response("JOIN_REQUESTED"));

        var result = participantService.join(DEBATE_ID, USER_ID);

        assertThat(result.status()).isEqualTo("JOIN_REQUESTED");
        verify(outboxHelper).saveOutbox(eq(String.valueOf(DEBATE_ID)), eq("debate"),
                eq(EventType.PARTICIPANT_JOIN_REQUESTED), any());
    }

    @Test
    void invite_clubKickedUser_isAllowedBecauseDebateAndClubMembershipAreIndependent() {
        var debate = clubDebate();
        when(helper.findActiveById(DEBATE_ID)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(DEBATE_ID, USER_ID)).thenReturn(Optional.empty());
        when(participantRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(debateMapper.toParticipantResponse(any())).thenReturn(response("INVITED"));

        var result = participantService.invite(DEBATE_ID, CREATOR_ID, new ParticipantInviteRequest(USER_ID));

        assertThat(result.status()).isEqualTo("INVITED");
        verify(helper, never()).findAcceptedClub(any(), any());
        verify(outboxHelper).saveOutbox(eq(String.valueOf(DEBATE_ID)), eq("debate"),
                eq(EventType.PARTICIPANT_INVITED), any());
    }

    @Test
    void join_kickedDebateParticipant_remainsBlocked() {
        var debate = clubDebate();
        var participant = com.founder.debateservice.entity.debate.DebateParticipant.builder()
                .id(5).debate(debate).userId(USER_ID)
                .status(com.founder.debateservice.entity.debate.ParticipantStatus.KICKED)
                .build();
        when(helper.findActiveByIdForUpdate(DEBATE_ID)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(DEBATE_ID, USER_ID)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> participantService.join(DEBATE_ID, USER_ID))
                .isInstanceOf(ParticipantException.class);
        verify(helper, never()).findAcceptedClub(any(), any());
        verify(participantRepository, never()).save(any());
    }

    @Test
    void join_existingAcceptedClubParticipantReturnsCurrentParticipantWithoutRepeatingSideEffects() {
        var debate = clubDebate();
        var participant = com.founder.debateservice.entity.debate.DebateParticipant.builder()
                .id(5).debate(debate).userId(USER_ID)
                .status(com.founder.debateservice.entity.debate.ParticipantStatus.ACCEPTED)
                .build();
        var response = response("ACCEPTED");
        when(helper.findActiveByIdForUpdate(DEBATE_ID)).thenReturn(debate);
        when(participantRepository.findByDebateIdAndUserIdForUpdate(DEBATE_ID, USER_ID)).thenReturn(Optional.of(participant));
        when(debateMapper.toParticipantResponse(participant)).thenReturn(response);

        assertThat(participantService.join(DEBATE_ID, USER_ID)).isEqualTo(response);
        verify(participantRepository, never()).save(any());
        verifyNoInteractions(userProfileCacheService, eventMapper, outboxHelper);
    }

    private Debate clubDebate() {
        return Debate.builder()
                .id(DEBATE_ID).creatorId(CREATOR_ID).title("Club Debate")
                .status(DebateStatus.DRAFT).format(DebateFormat.TEAM)
                .visibility(DebateVisibility.CLUB)
                .club(Club.builder().id(CLUB_ID).title("Club").build())
                .maxParticipants(10)
                .build();
    }

    private ParticipantResponse response(String status) {
        return ParticipantResponse.builder()
                .id(5)
                .user(ParticipantResponse.UserInfo.builder().userId(USER_ID).build())
                .side("OBSERVER")
                .role("PARTICIPANT")
                .status(status)
                .build();
    }
}
