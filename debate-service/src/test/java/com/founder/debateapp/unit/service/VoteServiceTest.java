package com.founder.debateapp.unit.service;

import com.founder.debateapp.dto.request.debate.VoteRequest;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.repository.debate.VoteRepository;
import com.founder.debateapp.service.core.DebateServiceHelper;
import com.founder.debateapp.service.core.vote.VoteService;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoteServiceTest {

    @Mock private VoteRepository voteRepository;
    @Mock private EventMapper eventMapper;
    @Mock private OutboxHelper outboxHelper;
    @Mock private DebateServiceHelper helper;

    @InjectMocks private VoteService voteService;

    private Debate buildLiveDebate(Integer id) {
        return Debate.builder().id(id).creatorId(1).title("Debate")
                .status(DebateStatus.LIVE).visibility(DebateVisibility.PUBLIC).build();
    }

    private DebateParticipant buildObserver(Integer debateId, Integer userId, ParticipantStatus status) {
        return DebateParticipant.builder()
                .id(1).debate(Debate.builder().id(debateId).title("d").build())
                .userId(userId).side(ParticipantSide.OBSERVER)
                .role(ParticipantRole.PARTICIPANT).status(status).build();
    }

    @Test
    void castVote_observerFirstVote_shouldCreateVote() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        var participant = buildObserver(1, 10, ParticipantStatus.ACCEPTED);
        when(helper.requireAcceptedObserver(1, 10)).thenReturn(participant);
        when(voteRepository.findByDebateIdAndVoterId(1, 10)).thenReturn(Optional.empty());
        when(voteRepository.save(any())).thenAnswer(inv -> {
            var v = inv.getArgument(0, Vote.class);
            ReflectionTestUtils.setField(v, "id", 1);
            return v;
        });
        when(eventMapper.toVoteCastEvent(any(Vote.class))).thenReturn(mock(com.founder.debateapp.event.sync.VoteCastEvent.class));

        voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR));

        verify(voteRepository).save(any(Vote.class));
        verify(outboxHelper).publishAndSave(any(), anyInt(), eq(com.founder.debateapp.entity.outbox.EventType.VOTE_CAST), any());
    }

    @Test
    void castVote_changeVote_shouldUpdateSide() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        var participant = buildObserver(1, 10, ParticipantStatus.ACCEPTED);
        when(helper.requireAcceptedObserver(1, 10)).thenReturn(participant);
        var existingVote = Vote.builder().id(1).debate(debate).voterId(10).side(ParticipantSide.FOR).build();
        when(voteRepository.findByDebateIdAndVoterId(1, 10)).thenReturn(Optional.of(existingVote));
        when(voteRepository.save(any())).thenReturn(existingVote);
        when(eventMapper.toVoteCastEvent(any(Vote.class), eq("FOR"))).thenReturn(mock(com.founder.debateapp.event.sync.VoteCastEvent.class));

        voteService.castVote(1, 10, new VoteRequest(ParticipantSide.AGAINST));

        assertThat(existingVote.getSide()).isEqualTo(ParticipantSide.AGAINST);
        verify(voteRepository).save(existingVote);
    }

    @Test
    void castVote_notLiveDebate_shouldThrowDebateNotLive() {
        var debate = Debate.builder().id(1).creatorId(1).title("d")
                .status(DebateStatus.DRAFT).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateNotLiveException()).when(helper).checkLiveStatus(debate);

        assertThatThrownBy(() -> voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(DebateNotLiveException.class);

        verify(voteRepository, never()).save(any());
    }

    @Test
    void castVote_debateNotFound_shouldThrowDebateNotFound() {
        when(helper.findActiveById(99)).thenThrow(new DebateNotFoundException());

        assertThatThrownBy(() -> voteService.castVote(99, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(DebateNotFoundException.class);
    }

    @Test
    void castVote_notParticipant_shouldThrowNotParticipant() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(helper.requireAcceptedObserver(1, 10)).thenThrow(new NotParticipantException());

        assertThatThrownBy(() -> voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(NotParticipantException.class);
    }

    @Test
    void castVote_nonObserver_shouldThrowOnlyObserverCanVote() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(helper.requireAcceptedObserver(1, 10)).thenThrow(new OnlyObserverCanVoteException());

        assertThatThrownBy(() -> voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(OnlyObserverCanVoteException.class);
    }

    @Test
    void getVoteCounts_shouldReturnCounts() {
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.FOR)).thenReturn(7L);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.AGAINST)).thenReturn(3L);

        var result = voteService.getVoteCounts(1);

        assertThat(result.forVotes()).isEqualTo(7);
        assertThat(result.againstVotes()).isEqualTo(3);
        assertThat(result.totalVotes()).isEqualTo(10);
    }

    @Test
    void getVoteCounts_noVotes_shouldReturnZero() {
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.FOR)).thenReturn(0L);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.AGAINST)).thenReturn(0L);

        var result = voteService.getVoteCounts(1);

        assertThat(result.totalVotes()).isEqualTo(0);
    }
}
