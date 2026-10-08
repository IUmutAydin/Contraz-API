package com.founder.debateservice.unit.service;

import com.founder.debateservice.entity.club.Club;
import com.founder.debateservice.entity.club.ClubMembership;
import com.founder.debateservice.entity.club.ClubMembershipRole;
import com.founder.debateservice.entity.club.ClubMembershipStatus;
import com.founder.debateservice.entity.club.ClubVisibility;
import com.founder.debateservice.exception.error.club.ClubException;
import com.founder.debateservice.kafka.inbound.club.ClubCreatedEvent;
import com.founder.debateservice.kafka.inbound.club.ClubDeletedEvent;
import com.founder.debateservice.kafka.inbound.club.ClubMembershipEvent;
import com.founder.debateservice.kafka.inbound.club.ClubUpdatedEvent;
import com.founder.debateservice.repository.club.ClubMembershipRepository;
import com.founder.debateservice.repository.club.ClubRepository;
import com.founder.debateservice.service.core.club.ClubSyncService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClubSyncServiceTest {

    @Mock
    private ClubRepository clubRepository;
    @Mock
    private ClubMembershipRepository membershipRepository;
    @InjectMocks
    private ClubSyncService service;

    @Test
    void syncCreated_createsOrUpdatesLocalClubSnapshot() {
        var event = new ClubCreatedEvent(7, "Club", "Description", "Rules", "banner",
                "PRIVATE", 42, false);
        when(clubRepository.findById(7)).thenReturn(Optional.empty());
        when(clubRepository.save(any(Club.class))).thenAnswer(invocation -> invocation.getArgument(0, Club.class));

        service.syncCreated(event);

        var captor = ArgumentCaptor.forClass(Club.class);
        verify(clubRepository).save(captor.capture());
        var saved = captor.getValue();
        assertThat(saved.getId()).isEqualTo(7);
        assertThat(saved.getTitle()).isEqualTo("Club");
        assertThat(saved.getDescription()).isEqualTo("Description");
        assertThat(saved.getRules()).isEqualTo("Rules");
        assertThat(saved.getBannerRef()).isEqualTo("banner");
        assertThat(saved.getVisibility()).isEqualTo(ClubVisibility.PRIVATE);
        assertThat(saved.getCreatorUserId()).isEqualTo(42);
        assertThat(saved.isDeleted()).isFalse();
    }

    @Test
    void syncUpdated_updatesExistingClubAndDeletionState() {
        var club = Club.builder().id(7).title("Old").visibility(ClubVisibility.PUBLIC).creatorUserId(1).build();
        var event = new ClubUpdatedEvent(7, "Updated", "Description", "Rules", "banner-2",
                "PUBLIC", 42, true);
        when(clubRepository.findById(7)).thenReturn(Optional.of(club));

        service.syncUpdated(event);

        assertThat(club.getTitle()).isEqualTo("Updated");
        assertThat(club.getBannerRef()).isEqualTo("banner-2");
        assertThat(club.getVisibility()).isEqualTo(ClubVisibility.PUBLIC);
        assertThat(club.getCreatorUserId()).isEqualTo(42);
        assertThat(club.isDeleted()).isTrue();
        verify(clubRepository).save(club);
    }

    @Test
    void syncDeleted_marksExistingClubDeleted() {
        var club = Club.builder().id(7).build();
        when(clubRepository.findById(7)).thenReturn(Optional.of(club));

        service.syncDeleted(new ClubDeletedEvent(7));

        assertThat(club.isDeleted()).isTrue();
        verify(clubRepository).save(club);
    }

    @Test
    void syncDeleted_missingClubIsIdempotent() {
        when(clubRepository.findById(7)).thenReturn(Optional.empty());

        service.syncDeleted(new ClubDeletedEvent(7));

        verify(clubRepository, never()).save(any(Club.class));
    }

    @Test
    void syncMembership_createsMembershipAfterClubIsSynchronized() {
        var event = membershipEvent("MODERATOR", "ACCEPTED");
        when(clubRepository.existsById(7)).thenReturn(true);
        when(membershipRepository.findByClubIdAndUserId(7, 42)).thenReturn(Optional.empty());
        when(membershipRepository.save(any(ClubMembership.class)))
                .thenAnswer(invocation -> invocation.getArgument(0, ClubMembership.class));

        service.syncMembership(event);

        var captor = ArgumentCaptor.forClass(ClubMembership.class);
        verify(membershipRepository).save(captor.capture());
        var saved = captor.getValue();
        assertThat(saved.getClubId()).isEqualTo(7);
        assertThat(saved.getUserId()).isEqualTo(42);
        assertThat(saved.getRole()).isEqualTo(ClubMembershipRole.MODERATOR);
        assertThat(saved.getStatus()).isEqualTo(ClubMembershipStatus.ACCEPTED);
    }

    @Test
    void syncMembership_updatesExistingMembership() {
        var membership = ClubMembership.builder().id(11).clubId(7).userId(42)
                .role(ClubMembershipRole.MEMBER).status(ClubMembershipStatus.JOIN_REQUESTED).build();
        when(clubRepository.existsById(7)).thenReturn(true);
        when(membershipRepository.findByClubIdAndUserId(7, 42)).thenReturn(Optional.of(membership));

        service.syncMembership(membershipEvent("MEMBER", "KICKED"));

        assertThat(membership.getRole()).isEqualTo(ClubMembershipRole.MEMBER);
        assertThat(membership.getStatus()).isEqualTo(ClubMembershipStatus.KICKED);
        verify(membershipRepository).save(membership);
    }

    @Test
    void syncMembership_beforeClubSyncThrowsDomainException() {
        when(clubRepository.existsById(7)).thenReturn(false);

        assertThatThrownBy(() -> service.syncMembership(membershipEvent("MEMBER", "ACCEPTED")))
                .isInstanceOf(ClubException.class)
                .hasMessage("Club not found");
        verify(membershipRepository, never()).save(any(ClubMembership.class));
    }

    private ClubMembershipEvent membershipEvent(String role, String status) {
        return new ClubMembershipEvent(9, 7, 42, "First", "Last", "user", "picture",
                role, status, "Club", 1, List.of(1, 2));
    }
}
