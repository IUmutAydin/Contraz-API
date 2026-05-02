package com.founder.debateapp.unit.service;

import com.founder.debateapp.dto.request.debate.VoteRequest;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.ParticipantRole;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.entity.debate.Vote;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.exception.error.debate.DebateNotLiveException;
import com.founder.debateapp.exception.error.debate.DebateNotFoundException;
import com.founder.debateapp.fixture.DebateFixture;
import com.founder.debateapp.fixture.UserFixture;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.VoteRepository;
import com.founder.debateapp.service.core.vote.VoteService;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoteServiceTest {

    @Mock
    private VoteRepository voteRepository;

    @Mock
    private DebateRepository debateRepository;

    @Mock
    private DebateParticipantRepository participantRepository;

    @Mock
    private EventMapper eventMapper;

    @Mock
    private OutboxHelper outboxHelper;

    @InjectMocks
    private VoteService voteService;

    @Test
    void castVote_liveDebate_noExistingVote_shouldCreate() {
        Integer debateId = 1;
        User voter = UserFixture.participant();
        Debate debate = DebateFixture.liveDebate(debateId, UserFixture.creator());
        VoteRequest request = new VoteRequest(ParticipantSide.FOR);

        when(debateRepository.findByIdAndDeletedFalse(debateId)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserId(debateId, voter.getId())).thenReturn(Optional.of(
                DebateParticipant.builder().id(1).debate(debate).user(voter)
                        .role(ParticipantRole.PARTICIPANT).status(ParticipantStatus.ACCEPTED).build()));
        when(voteRepository.findByDebateIdAndVoterId(debateId, voter.getId())).thenReturn(Optional.empty());
        when(voteRepository.save(any(Vote.class))).thenAnswer(invocation -> {
            Vote vote = invocation.getArgument(0);
            vote.setId(1);
            return vote;
        });

        voteService.castVote(debateId, voter, request);

        ArgumentCaptor<Vote> voteCaptor = ArgumentCaptor.forClass(Vote.class);
        verify(voteRepository).save(voteCaptor.capture());
        Vote saved = voteCaptor.getValue();
        assertThat(saved.getDebate()).isEqualTo(debate);
        assertThat(saved.getVoter()).isEqualTo(voter);
        assertThat(saved.getSide()).isEqualTo(ParticipantSide.FOR);

        verify(outboxHelper).publishAndSave(eq(AggregateType.VOTE), eq(1), eq(EventType.VOTE_CAST), any());
    }

    @Test
    void castVote_liveDebate_existingVote_shouldUpdate() {
        Integer debateId = 1;
        User voter = UserFixture.participant();
        Debate debate = DebateFixture.liveDebate(debateId, UserFixture.creator());
        Vote existingVote = Vote.builder()
                .id(10)
                .debate(debate)
                .voter(voter)
                .side(ParticipantSide.FOR)
                .build();
        VoteRequest request = new VoteRequest(ParticipantSide.AGAINST);

        when(debateRepository.findByIdAndDeletedFalse(debateId)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserId(debateId, voter.getId())).thenReturn(Optional.of(
                DebateParticipant.builder().id(1).debate(debate).user(voter)
                        .role(ParticipantRole.PARTICIPANT).status(ParticipantStatus.ACCEPTED).build()));
        when(voteRepository.findByDebateIdAndVoterId(debateId, voter.getId())).thenReturn(Optional.of(existingVote));
        when(voteRepository.save(any(Vote.class))).thenReturn(existingVote);

        voteService.castVote(debateId, voter, request);

        ArgumentCaptor<Vote> voteCaptor = ArgumentCaptor.forClass(Vote.class);
        verify(voteRepository).save(voteCaptor.capture());
        Vote saved = voteCaptor.getValue();
        assertThat(saved.getSide()).isEqualTo(ParticipantSide.AGAINST);
        assertThat(saved.getId()).isEqualTo(10);

        verify(outboxHelper).publishAndSave(eq(AggregateType.VOTE), eq(10), eq(EventType.VOTE_CAST), any());
    }

    @Test
    void castVote_notLiveDebate_shouldThrow() {
        Integer debateId = 1;
        User voter = UserFixture.participant();
        Debate debate = DebateFixture.withId(debateId, UserFixture.creator());
        VoteRequest request = new VoteRequest(ParticipantSide.FOR);

        when(debateRepository.findByIdAndDeletedFalse(debateId)).thenReturn(Optional.of(debate));

        assertThatThrownBy(() -> voteService.castVote(debateId, voter, request))
                .isInstanceOf(DebateNotLiveException.class);

        verify(voteRepository, never()).save(any());
        verify(outboxHelper, never()).publishAndSave(any(AggregateType.class), anyInt(), any(EventType.class), any());
    }

    @Test
    void castVote_notFoundDebate_shouldThrow() {
        Integer debateId = 99;
        User voter = UserFixture.participant();
        VoteRequest request = new VoteRequest(ParticipantSide.FOR);

        when(debateRepository.findByIdAndDeletedFalse(debateId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> voteService.castVote(debateId, voter, request))
                .isInstanceOf(DebateNotFoundException.class);

        verify(voteRepository, never()).save(any());
        verify(outboxHelper, never()).publishAndSave(any(AggregateType.class), anyInt(), any(EventType.class), any());
    }

    @Test
    void getVoteCounts_shouldReturnCounts() {
        Integer debateId = 1;

        when(voteRepository.countByDebateIdAndSide(debateId, ParticipantSide.FOR)).thenReturn(7L);
        when(voteRepository.countByDebateIdAndSide(debateId, ParticipantSide.AGAINST)).thenReturn(3L);

        VoteCountResponse response = voteService.getVoteCounts(debateId);

        assertThat(response.forVotes()).isEqualTo(7L);
        assertThat(response.againstVotes()).isEqualTo(3L);
        assertThat(response.totalVotes()).isEqualTo(10L);
    }
}
