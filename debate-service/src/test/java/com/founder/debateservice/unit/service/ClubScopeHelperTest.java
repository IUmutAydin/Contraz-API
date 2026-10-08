package com.founder.debateservice.unit.service;

import com.founder.debateservice.entity.club.Club;
import com.founder.debateservice.entity.club.ClubMembershipStatus;
import com.founder.debateservice.entity.debate.DebateParticipant;
import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.repository.club.ClubMembershipRepository;
import com.founder.debateservice.repository.club.ClubRepository;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.service.core.DebateServiceHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClubScopeHelperTest {

    @Mock
    private DebateRepository debateRepository;
    @Mock
    private DebateParticipantRepository participantRepository;
    @Mock
    private ClubRepository clubRepository;
    @Mock
    private ClubMembershipRepository clubMembershipRepository;

    @InjectMocks
    private DebateServiceHelper helper;

    @Test
    void findAcceptedClub_returnsReferenceOnlyForAcceptedMember() {
        var club = Club.builder().id(7).title("Club").build();
        when(clubMembershipRepository.existsByClubIdAndUserIdAndStatus(7, 42, ClubMembershipStatus.ACCEPTED))
                .thenReturn(true);
        when(clubRepository.getReferenceById(7)).thenReturn(club);

        assertThat(helper.findAcceptedClub(7, 42)).containsSame(club);
        verify(clubRepository).getReferenceById(7);
    }

    @Test
    void findAcceptedClub_rejectsNonMemberWithoutLoadingClub() {
        when(clubMembershipRepository.existsByClubIdAndUserIdAndStatus(7, 42, ClubMembershipStatus.ACCEPTED))
                .thenReturn(false);

        assertThat(helper.findAcceptedClub(7, 42)).isEmpty();
        verify(clubRepository, org.mockito.Mockito.never()).getReferenceById(eq(7));
    }
}
