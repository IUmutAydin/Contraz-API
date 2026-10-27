package com.founder.userservice.unit.service.club;

import com.founder.userservice.dto.request.club.ClubCreateRequest;
import com.founder.userservice.dto.request.club.ClubMemberInviteRequest;
import com.founder.userservice.dto.request.club.ClubUpdateRequest;
import com.founder.userservice.dto.response.club.ClubMembershipResponse;
import com.founder.userservice.dto.response.club.ClubResponse;
import com.founder.userservice.entity.club.Club;
import com.founder.userservice.entity.club.ClubMembership;
import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import com.founder.userservice.entity.club.ClubVisibility;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.exception.error.club.ClubException;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.club.ClubEventMapper;
import com.founder.userservice.mapper.club.ClubMapper;
import com.founder.userservice.mapper.club.ClubMembershipMapper;
import com.founder.userservice.repository.club.ClubMembershipRepository;
import com.founder.userservice.repository.club.ClubRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.service.club.ClubService;
import jakarta.persistence.Tuple;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClubServiceTest {

    private static final Integer CREATOR_ID = 1;
    private static final Integer MEMBER_ID = 2;
    private static final Integer CLUB_ID = 10;
    private static final Integer SECOND_CLUB_ID = 11;

    @Mock
    private ClubRepository clubRepository;
    @Mock
    private ClubMembershipRepository membershipRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ClubMapper clubMapper;
    @Mock
    private ClubMembershipMapper membershipMapper;
    @Mock
    private ClubEventMapper eventMapper;
    @Mock
    private OutboxHelper outboxHelper;

    @InjectMocks
    private ClubService clubService;

    @Test
    void create_createsAcceptedCreatorMembershipAndPublishesEvents() {
        var creator = user(CREATOR_ID);
        var request = new ClubCreateRequest("Debate Club", "Description", "Rules", ClubVisibility.PUBLIC);
        var response = ClubResponse.builder().id(CLUB_ID).title("Debate Club").memberCount(1).build();

        when(userRepository.findById(CREATOR_ID)).thenReturn(Optional.of(creator));
        when(clubRepository.save(any(Club.class))).thenAnswer(invocation -> {
            var club = invocation.getArgument(0, Club.class);
            club.setId(CLUB_ID);
            return club;
        });
        when(membershipRepository.save(any(ClubMembership.class)))
                .thenAnswer(invocation -> invocation.getArgument(0, ClubMembership.class));
        when(membershipRepository.countByClubIdAndStatus(CLUB_ID, ClubMembershipStatus.ACCEPTED)).thenReturn(1L);
        when(clubMapper.toResponse(any(Club.class), eq(1L))).thenReturn(response);

        var result = clubService.create(CREATOR_ID, request);

        assertThat(result).isEqualTo(response);
        var membershipCaptor = ArgumentCaptor.forClass(ClubMembership.class);
        verify(membershipRepository).save(membershipCaptor.capture());
        assertThat(membershipCaptor.getValue().getRole()).isEqualTo(ClubMembershipRole.CREATOR);
        assertThat(membershipCaptor.getValue().getStatus()).isEqualTo(ClubMembershipStatus.ACCEPTED);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"), eq(EventType.CLUB_CREATED), any());
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"), eq(EventType.CLUB_MEMBER_JOINED), any());
    }

    @Test
    void list_returnsActiveClubsWithoutMembershipFiltering() {
        var pageable = PageRequest.of(0, 20);
        var club = club(ClubVisibility.PRIVATE);
        var secondClub = club(SECOND_CLUB_ID, ClubVisibility.PUBLIC);
        var response = ClubResponse.builder().id(CLUB_ID).title("Private Club").memberCount(2).build();
        var secondResponse = ClubResponse.builder().id(SECOND_CLUB_ID).title("Public Club").memberCount(4).build();
        var firstCount = memberCount(CLUB_ID, 2L);
        var secondCount = memberCount(SECOND_CLUB_ID, 4L);

        when(clubRepository.findAllByDeletedFalse(pageable))
                .thenReturn(new PageImpl<>(List.of(club, secondClub), pageable, 2));
        when(membershipRepository.countMembersByClubIdsAndStatus(
                List.of(CLUB_ID, SECOND_CLUB_ID), ClubMembershipStatus.ACCEPTED))
                .thenReturn(List.of(firstCount, secondCount));
        when(clubMapper.toResponse(club, 2L)).thenReturn(response);
        when(clubMapper.toResponse(secondClub, 4L)).thenReturn(secondResponse);

        var result = clubService.list(pageable);

        assertThat(result.getContent()).containsExactly(response, secondResponse);
        verify(clubRepository).findAllByDeletedFalse(pageable);
        verify(membershipRepository).countMembersByClubIdsAndStatus(
                List.of(CLUB_ID, SECOND_CLUB_ID), ClubMembershipStatus.ACCEPTED);
        verify(membershipRepository, never()).countByClubIdAndStatus(any(), any());
    }

    @Test
    void list_memberCountSortUsesProjectedCountWithoutBatchQuery() {
        var pageable = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "memberCount"));
        var unsortedPageable = PageRequest.of(0, 20);
        var club = club(ClubVisibility.PUBLIC);
        var row = mock(Tuple.class);
        var response = ClubResponse.builder().id(CLUB_ID).memberCount(3).build();

        when(clubRepository.findActiveClubsByMemberCount(
                "", ClubMembershipStatus.ACCEPTED, unsortedPageable))
                .thenReturn(new PageImpl<>(List.of(row), unsortedPageable, 1));
        when(row.get("club", Club.class)).thenReturn(club);
        when(row.get("memberCount", Long.class)).thenReturn(3L);
        when(clubMapper.toResponse(club, 3L)).thenReturn(response);

        assertThat(clubService.list(pageable).getContent()).containsExactly(response);
        verifyNoInteractions(membershipRepository);
    }

    @Test
    void search_trimsQueryAndReturnsMatchingClubs() {
        var pageable = PageRequest.of(0, 20);
        var club = club(ClubVisibility.PUBLIC);
        var response = ClubResponse.builder().id(CLUB_ID).title("Debate Club").memberCount(2).build();
        var memberCount = memberCount(CLUB_ID, 2L);

        when(clubRepository.searchActiveClubs("debate", pageable))
                .thenReturn(new PageImpl<>(List.of(club), pageable, 1));
        when(membershipRepository.countMembersByClubIdsAndStatus(
                List.of(CLUB_ID), ClubMembershipStatus.ACCEPTED))
                .thenReturn(List.of(memberCount));
        when(clubMapper.toResponse(club, 2L)).thenReturn(response);

        var result = clubService.search("  debate  ", pageable);

        assertThat(result.getContent()).containsExactly(response);
        verify(clubRepository).searchActiveClubs("debate", pageable);
    }

    @Test
    void search_memberCountSortTrimsQueryAndUsesProjectedCount() {
        var pageable = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "memberCount"));
        var unsortedPageable = PageRequest.of(1, 5);
        var club = club(ClubVisibility.PUBLIC);
        var row = mock(Tuple.class);
        var response = ClubResponse.builder().id(CLUB_ID).memberCount(2).build();

        when(clubRepository.findActiveClubsByMemberCount(
                "debate", ClubMembershipStatus.ACCEPTED, unsortedPageable))
                .thenReturn(new PageImpl<>(List.of(row), unsortedPageable, 6));
        when(row.get("club", Club.class)).thenReturn(club);
        when(row.get("memberCount", Long.class)).thenReturn(2L);
        when(clubMapper.toResponse(club, 2L)).thenReturn(response);

        assertThat(clubService.search("  debate  ", pageable).getContent()).containsExactly(response);
        verifyNoInteractions(membershipRepository);
    }

    @Test
    void participated_returnsAcceptedClubsForUser() {
        var pageable = PageRequest.of(0, 20);
        var club = club(ClubVisibility.PRIVATE);
        var response = ClubResponse.builder().id(CLUB_ID).title("Private Club").memberCount(1).build();
        var memberCount = memberCount(CLUB_ID, 1L);

        when(membershipRepository.findParticipatedClubs(
                MEMBER_ID, ClubMembershipStatus.ACCEPTED, EnumSet.allOf(ClubMembershipRole.class),
                AccountStatus.ACTIVE, pageable))
                .thenReturn(new PageImpl<>(List.of(club), pageable, 1));
        when(membershipRepository.countMembersByClubIdsAndStatus(
                List.of(CLUB_ID), ClubMembershipStatus.ACCEPTED))
                .thenReturn(List.of(memberCount));
        when(clubMapper.toResponse(club, 1L)).thenReturn(response);

        var result = clubService.participated(MEMBER_ID, null, pageable);

        assertThat(result.getContent()).containsExactly(response);
        verify(membershipRepository).findParticipatedClubs(
                MEMBER_ID, ClubMembershipStatus.ACCEPTED, EnumSet.allOf(ClubMembershipRole.class),
                AccountStatus.ACTIVE, pageable);
    }

    @ParameterizedTest
    @EnumSource(ClubMembershipRole.class)
    void participated_filtersAcceptedClubsByRole(ClubMembershipRole role) {
        var pageable = PageRequest.of(0, 20);
        when(membershipRepository.findParticipatedClubs(
                MEMBER_ID, ClubMembershipStatus.ACCEPTED, EnumSet.of(role), AccountStatus.ACTIVE, pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        assertThat(clubService.participated(MEMBER_ID, role, pageable)).isEmpty();
        verify(membershipRepository).findParticipatedClubs(
                MEMBER_ID, ClubMembershipStatus.ACCEPTED, EnumSet.of(role), AccountStatus.ACTIVE, pageable);
    }

    @Test
    void get_returnsPrivateClubWithoutMembershipCheck() {
        var club = club(ClubVisibility.PRIVATE);
        var response = ClubResponse.builder().id(CLUB_ID).title("Private Club").memberCount(0).build();
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club));
        when(membershipRepository.countByClubIdAndStatus(CLUB_ID, ClubMembershipStatus.ACCEPTED)).thenReturn(0L);
        when(clubMapper.toResponse(club, 0L)).thenReturn(response);

        assertThat(clubService.get(CLUB_ID)).isEqualTo(response);
    }

    @Test
    void update_creatorCanUpdateClubAndPublishesEvent() {
        var club = club(ClubVisibility.PUBLIC);
        var request = new ClubUpdateRequest("Updated", "New description", "New rules", ClubVisibility.PRIVATE);
        var response = ClubResponse.builder().id(CLUB_ID).title("Updated").visibility(ClubVisibility.PRIVATE).build();
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club));
        when(clubRepository.save(club)).thenReturn(club);
        when(membershipRepository.countByClubIdAndStatus(CLUB_ID, ClubMembershipStatus.ACCEPTED)).thenReturn(1L);
        when(clubMapper.toResponse(club, 1L)).thenReturn(response);

        var result = clubService.update(CREATOR_ID, CLUB_ID, request);

        assertThat(result).isEqualTo(response);
        assertThat(club.getTitle()).isEqualTo("Updated");
        assertThat(club.getVisibility()).isEqualTo(ClubVisibility.PRIVATE);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"), eq(EventType.CLUB_UPDATED), any());
    }

    @Test
    void update_acceptedModeratorCanUpdateClub() {
        var club = club(ClubVisibility.PUBLIC);
        var request = new ClubUpdateRequest("Updated", null, null, ClubVisibility.PUBLIC);
        var response = ClubResponse.builder().id(CLUB_ID).title("Updated").memberCount(2).build();
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club));
        when(membershipRepository.existsByClubIdAndUserIdAndStatusAndRoleAndDeletedFalse(
                CLUB_ID, MEMBER_ID, ClubMembershipStatus.ACCEPTED, ClubMembershipRole.MODERATOR))
                .thenReturn(true);
        when(clubRepository.save(club)).thenReturn(club);
        when(membershipRepository.countByClubIdAndStatus(CLUB_ID, ClubMembershipStatus.ACCEPTED)).thenReturn(2L);
        when(clubMapper.toResponse(club, 2L)).thenReturn(response);

        assertThat(clubService.update(MEMBER_ID, CLUB_ID, request)).isEqualTo(response);
    }

    @Test
    void update_nonManagerIsDenied() {
        var club = club(ClubVisibility.PUBLIC);
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club));

        assertThatThrownBy(() -> clubService.update(MEMBER_ID, CLUB_ID,
                new ClubUpdateRequest("Updated", null, null, ClubVisibility.PUBLIC)))
                .isInstanceOf(ClubException.class);
        verify(clubRepository, never()).save(any(Club.class));
    }

    @Test
    void delete_creatorSoftDeletesClubAndPublishesEvent() {
        var club = club(ClubVisibility.PUBLIC);
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club));
        when(clubRepository.save(club)).thenReturn(club);

        clubService.delete(CREATOR_ID, CLUB_ID);

        assertThat(club.isDeleted()).isTrue();
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"), eq(EventType.CLUB_DELETED), any());
    }

    @Test
    void delete_nonCreatorIsDenied() {
        var club = club(ClubVisibility.PUBLIC);
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club));

        assertThatThrownBy(() -> clubService.delete(MEMBER_ID, CLUB_ID))
                .isInstanceOf(ClubException.class);
        verify(clubRepository, never()).save(any(Club.class));
    }

    @Test
    void deleteByAdmin_softDeletesClubAndPublishesEvent() {
        var club = club(ClubVisibility.PUBLIC);
        when(clubRepository.findById(CLUB_ID)).thenReturn(Optional.of(club));

        clubService.deleteByAdmin(CLUB_ID);

        assertThat(club.isDeleted()).isTrue();
        verify(clubRepository).save(club);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"), eq(EventType.CLUB_DELETED), any());
    }

    @Test
    void restore_deletedClub_makesClubVisibleAndPublishesEvent() {
        var club = club(ClubVisibility.PUBLIC);
        club.setDeleted(true);
        when(clubRepository.findById(CLUB_ID)).thenReturn(Optional.of(club));

        clubService.restore(CLUB_ID);

        assertThat(club.isDeleted()).isFalse();
        verify(clubRepository).save(club);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"), eq(EventType.CLUB_UPDATED), any());
    }

    @Test
    void join_publicClubAcceptsNewMemberAndPublishesJoinedEvent() {
        var user = user(MEMBER_ID);
        var club = club(ClubVisibility.PUBLIC);
        var response = ClubMembershipResponse.builder().clubId(CLUB_ID).userId(MEMBER_ID)
                .role(ClubMembershipRole.MEMBER).status(ClubMembershipStatus.ACCEPTED).build();
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user));
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.empty());
        when(membershipRepository.save(any(ClubMembership.class)))
                .thenAnswer(invocation -> invocation.getArgument(0, ClubMembership.class));
        when(membershipMapper.toResponse(any(ClubMembership.class))).thenReturn(response);

        assertThat(clubService.join(MEMBER_ID, CLUB_ID)).isEqualTo(response);
        var captor = ArgumentCaptor.forClass(ClubMembership.class);
        verify(membershipRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(ClubMembershipStatus.ACCEPTED);
        verify(membershipRepository).findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"), eq(EventType.CLUB_MEMBER_JOINED), any());
    }

    @Test
    void join_privateClubCreatesJoinRequestForManagers() {
        var user = user(MEMBER_ID);
        var club = club(ClubVisibility.PRIVATE);
        var response = ClubMembershipResponse.builder().clubId(CLUB_ID).userId(MEMBER_ID)
                .role(ClubMembershipRole.MEMBER).status(ClubMembershipStatus.JOIN_REQUESTED).build();
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user));
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.empty());
        when(membershipRepository.save(any(ClubMembership.class)))
                .thenAnswer(invocation -> invocation.getArgument(0, ClubMembership.class));
        when(membershipRepository.findUserIdsByClubIdAndStatusAndRoleIn(
                eq(CLUB_ID), eq(ClubMembershipStatus.ACCEPTED), anyList())).thenReturn(List.of(CREATOR_ID));
        when(membershipMapper.toResponse(any(ClubMembership.class))).thenReturn(response);

        clubService.join(MEMBER_ID, CLUB_ID);

        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"),
                eq(EventType.CLUB_MEMBER_JOIN_REQUESTED), any());
        verify(membershipRepository).findUserIdsByClubIdAndStatusAndRoleIn(
                eq(CLUB_ID), eq(ClubMembershipStatus.ACCEPTED), anyList());
    }

    @Test
    void join_existingAcceptedMembershipReturnsCurrentMembershipWithoutRepeatingSideEffects() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.ACCEPTED);
        var response = ClubMembershipResponse.builder().clubId(CLUB_ID).userId(MEMBER_ID)
                .role(ClubMembershipRole.MEMBER).status(ClubMembershipStatus.ACCEPTED).build();
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));
        when(membershipMapper.toResponse(membership)).thenReturn(response);

        assertThat(clubService.join(MEMBER_ID, CLUB_ID)).isEqualTo(response);

        verify(membershipRepository, never()).save(any(ClubMembership.class));
        verify(outboxHelper, never()).saveOutbox(any(), any(), any(), any());
    }

    @Test
    void join_existingJoinRequestReturnsCurrentMembershipWithoutRepeatingSideEffects() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.JOIN_REQUESTED);
        var response = ClubMembershipResponse.builder().clubId(CLUB_ID).userId(MEMBER_ID)
                .role(ClubMembershipRole.MEMBER).status(ClubMembershipStatus.JOIN_REQUESTED).build();
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PRIVATE)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID))
                .thenReturn(Optional.of(membership));
        when(membershipMapper.toResponse(membership)).thenReturn(response);

        assertThat(clubService.join(MEMBER_ID, CLUB_ID)).isEqualTo(response);

        verify(membershipRepository, never()).save(any(ClubMembership.class));
        verify(outboxHelper, never()).saveOutbox(any(), any(), any(), any());
    }

    @ParameterizedTest
    @EnumSource(value = ClubMembershipStatus.class, names = {"KICKED"})
    void join_disallowedExistingStatesAreRejected(ClubMembershipStatus status) {
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID))
                .thenReturn(Optional.of(membership(MEMBER_ID, ClubMembershipRole.MEMBER, status)));

        assertThatThrownBy(() -> clubService.join(MEMBER_ID, CLUB_ID))
                .isInstanceOf(ClubException.class);
        verify(membershipRepository, never()).save(any(ClubMembership.class));
        verify(outboxHelper, never()).saveOutbox(any(), any(), any(), any());
    }

    @ParameterizedTest
    @EnumSource(value = ClubMembershipStatus.class, names = {"INVITED", "DECLINED", "LEFT"})
    void join_reactivatesPreviousMembership(ClubMembershipStatus status) {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MODERATOR, status);
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));
        when(membershipRepository.save(membership)).thenReturn(membership);
        when(membershipMapper.toResponse(membership)).thenReturn(ClubMembershipResponse.builder().build());

        clubService.join(MEMBER_ID, CLUB_ID);

        assertThat(membership.getRole()).isEqualTo(ClubMembershipRole.MEMBER);
        assertThat(membership.getStatus()).isEqualTo(ClubMembershipStatus.ACCEPTED);
        verify(membershipRepository).save(membership);
    }

    @Test
    void invite_managerCreatesInvitationWithDefaultMemberRole() {
        var target = user(MEMBER_ID);
        var club = club(ClubVisibility.PRIVATE);
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(target));
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.empty());
        when(membershipRepository.save(any(ClubMembership.class)))
                .thenAnswer(invocation -> invocation.getArgument(0, ClubMembership.class));

        clubService.invite(CREATOR_ID, CLUB_ID, new ClubMemberInviteRequest(MEMBER_ID));

        var captor = ArgumentCaptor.forClass(ClubMembership.class);
        verify(membershipRepository).save(captor.capture());
        assertThat(captor.getValue().getRole()).isEqualTo(ClubMembershipRole.MEMBER);
        assertThat(captor.getValue().getStatus()).isEqualTo(ClubMembershipStatus.INVITED);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"),
                eq(EventType.CLUB_MEMBER_INVITED), any());
    }

    @Test
    void invite_cannotInviteClubCreator() {
        when(userRepository.findById(CREATOR_ID)).thenReturn(Optional.of(user(CREATOR_ID)));
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));

        assertThatThrownBy(() -> clubService.invite(CREATOR_ID, CLUB_ID,
                new ClubMemberInviteRequest(CREATOR_ID)))
                .isInstanceOf(ClubException.class);
        verify(membershipRepository, never()).save(any(ClubMembership.class));
    }

    @Test
    void invite_acceptedMemberCannotBeInvitedAgain() {
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID))
                .thenReturn(Optional.of(membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.ACCEPTED)));

        assertThatThrownBy(() -> clubService.invite(CREATOR_ID, CLUB_ID,
                new ClubMemberInviteRequest(MEMBER_ID)))
                .isInstanceOf(ClubException.class);
    }

    @Test
    void invite_pendingInvitationIsIdempotent() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.INVITED);
        var response = ClubMembershipResponse.builder()
                .userId(MEMBER_ID)
                .role(ClubMembershipRole.MEMBER)
                .status(ClubMembershipStatus.INVITED)
                .build();
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));
        when(membershipMapper.toResponse(membership)).thenReturn(response);

        var result = clubService.invite(CREATOR_ID, CLUB_ID, new ClubMemberInviteRequest(MEMBER_ID));

        assertThat(result).isSameAs(response);
        verify(membershipRepository).findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID);
        verify(membershipRepository, never()).save(any(ClubMembership.class));
        verify(outboxHelper, never()).saveOutbox(any(), any(), any(), any());
    }

    @Test
    void accept_invitedUserCanAcceptOwnInvitation() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.INVITED);
        var response = ClubMembershipResponse.builder()
                .userId(MEMBER_ID)
                .role(ClubMembershipRole.MEMBER)
                .status(ClubMembershipStatus.ACCEPTED)
                .build();
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PRIVATE)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));
        when(membershipRepository.save(membership)).thenReturn(membership);
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(membershipMapper.toResponse(membership)).thenReturn(response);

        var result = clubService.accept(CLUB_ID, MEMBER_ID);

        assertThat(result).isEqualTo(response);
        assertThat(membership.getRole()).isEqualTo(ClubMembershipRole.MEMBER);
        assertThat(membership.getStatus()).isEqualTo(ClubMembershipStatus.ACCEPTED);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"),
                eq(EventType.CLUB_MEMBER_ACCEPTED), any());
    }

    @Test
    void accept_alreadyAcceptedMembershipReturnsCurrentMembershipWithoutRepeatingSideEffects() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.ACCEPTED);
        var response = ClubMembershipResponse.builder().userId(MEMBER_ID)
                .role(ClubMembershipRole.MEMBER).status(ClubMembershipStatus.ACCEPTED).build();
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID))
                .thenReturn(Optional.of(membership));
        when(membershipMapper.toResponse(membership)).thenReturn(response);

        assertThat(clubService.accept(CLUB_ID, MEMBER_ID)).isEqualTo(response);

        verify(membershipRepository, never()).save(any(ClubMembership.class));
        verifyNoInteractions(outboxHelper, userRepository, clubRepository);
    }

    @Test
    void accept_joinRequestedMembershipShouldBeRejected() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.JOIN_REQUESTED);
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));

        assertThatThrownBy(() -> clubService.accept(CLUB_ID, MEMBER_ID))
                .isInstanceOf(ClubException.class);
        verify(membershipRepository, never()).save(any(ClubMembership.class));
    }

    @Test
    void approve_managerCanApproveJoinRequest() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.JOIN_REQUESTED);
        var response = ClubMembershipResponse.builder()
                .userId(MEMBER_ID)
                .role(ClubMembershipRole.MEMBER)
                .status(ClubMembershipStatus.ACCEPTED)
                .build();
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PRIVATE)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));
        when(membershipRepository.save(membership)).thenReturn(membership);
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(membershipMapper.toResponse(membership)).thenReturn(response);

        var result = clubService.approve(CLUB_ID, MEMBER_ID, CREATOR_ID);

        assertThat(result).isEqualTo(response);
        assertThat(membership.getRole()).isEqualTo(ClubMembershipRole.MEMBER);
        assertThat(membership.getStatus()).isEqualTo(ClubMembershipStatus.ACCEPTED);
    }

    @Test
    void approve_alreadyAcceptedMembershipReturnsCurrentMembershipWithoutRepeatingSideEffects() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.ACCEPTED);
        var response = ClubMembershipResponse.builder().userId(MEMBER_ID)
                .role(ClubMembershipRole.MEMBER).status(ClubMembershipStatus.ACCEPTED).build();
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PRIVATE)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID))
                .thenReturn(Optional.of(membership));
        when(membershipMapper.toResponse(membership)).thenReturn(response);

        assertThat(clubService.approve(CLUB_ID, MEMBER_ID, CREATOR_ID)).isEqualTo(response);

        verify(membershipRepository, never()).save(any(ClubMembership.class));
        verifyNoInteractions(outboxHelper, userRepository);
    }

    @Test
    void approve_nonManagerIsDenied() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.JOIN_REQUESTED);
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PRIVATE)));
        when(membershipRepository.existsByClubIdAndUserIdAndStatusAndRoleAndDeletedFalse(
                CLUB_ID, 3, ClubMembershipStatus.ACCEPTED, ClubMembershipRole.MODERATOR)).thenReturn(false);

        assertThatThrownBy(() -> clubService.approve(CLUB_ID, MEMBER_ID, 3))
                .isInstanceOf(ClubException.class);
        verify(membershipRepository, never()).save(any(ClubMembership.class));
    }

    @Test
    void decline_invitedUserDeclinesOwnInvitation() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.INVITED);
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PRIVATE)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));
        when(membershipRepository.save(membership)).thenReturn(membership);
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(membershipRepository.findUserIdsByClubIdAndStatusAndRoleIn(
                eq(CLUB_ID), eq(ClubMembershipStatus.ACCEPTED), anyList())).thenReturn(List.of(CREATOR_ID));

        clubService.decline(CLUB_ID, MEMBER_ID);

        assertThat(membership.getRole()).isEqualTo(ClubMembershipRole.MEMBER);
        assertThat(membership.getStatus()).isEqualTo(ClubMembershipStatus.DECLINED);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"),
                eq(EventType.CLUB_MEMBER_DECLINED), any());
        verify(membershipRepository).findUserIdsByClubIdAndStatusAndRoleIn(
                eq(CLUB_ID), eq(ClubMembershipStatus.ACCEPTED), anyList());
    }

    @Test
    void decline_alreadyDeclinedInvitationDoesNothing() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.DECLINED);
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID))
                .thenReturn(Optional.of(membership));

        clubService.decline(CLUB_ID, MEMBER_ID);

        verify(membershipRepository, never()).save(any(ClubMembership.class));
        verifyNoInteractions(outboxHelper, userRepository, clubRepository);
    }

    @Test
    void decline_joinRequestedMembershipShouldBeRejected() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.JOIN_REQUESTED);
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));

        assertThatThrownBy(() -> clubService.decline(CLUB_ID, MEMBER_ID))
                .isInstanceOf(ClubException.class);
        verify(membershipRepository, never()).save(any(ClubMembership.class));
    }

    @Test
    void leave_acceptedMemberMovesToLeft() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MODERATOR, ClubMembershipStatus.ACCEPTED);
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(membershipRepository.save(membership)).thenReturn(membership);

        clubService.leave(MEMBER_ID, CLUB_ID);

        assertThat(membership.getRole()).isEqualTo(ClubMembershipRole.MEMBER);
        assertThat(membership.getStatus()).isEqualTo(ClubMembershipStatus.LEFT);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"),
                eq(EventType.CLUB_MEMBER_LEFT), any());
    }

    @Test
    void leave_alreadyLeftMemberDoesNothing() {
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(
                membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.LEFT)));

        clubService.leave(MEMBER_ID, CLUB_ID);

        verify(membershipRepository, never()).save(any(ClubMembership.class));
        verifyNoInteractions(outboxHelper, userRepository);
    }

    @Test
    void leave_creatorCannotLeaveClub() {
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));

        assertThatThrownBy(() -> clubService.leave(CREATOR_ID, CLUB_ID))
                .isInstanceOf(ClubException.class);
        verify(membershipRepository, never()).findByClubIdAndUserIdForUpdate(any(), any());
    }

    @Test
    void kick_managerKicksAcceptedMember() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MODERATOR, ClubMembershipStatus.ACCEPTED);
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(membershipRepository.save(membership)).thenReturn(membership);

        clubService.kick(CREATOR_ID, CLUB_ID, MEMBER_ID);

        assertThat(membership.getRole()).isEqualTo(ClubMembershipRole.MEMBER);
        assertThat(membership.getStatus()).isEqualTo(ClubMembershipStatus.KICKED);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"),
                eq(EventType.CLUB_MEMBER_KICKED), any());
    }

    @Test
    void unkick_managerMovesKickedMemberToLeft() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.KICKED);
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(membershipRepository.save(membership)).thenReturn(membership);

        clubService.unkick(CREATOR_ID, CLUB_ID, MEMBER_ID);

        assertThat(membership.getStatus()).isEqualTo(ClubMembershipStatus.LEFT);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"),
                eq(EventType.CLUB_MEMBER_UNKICKED), any());
    }

    @Test
    void assignModerator_changesAcceptedMemberRole() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.ACCEPTED);
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(membershipRepository.save(membership)).thenReturn(membership);

        clubService.assignModerator(CREATOR_ID, CLUB_ID, MEMBER_ID);

        assertThat(membership.getRole()).isEqualTo(ClubMembershipRole.MODERATOR);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"),
                eq(EventType.CLUB_MEMBER_MODERATOR_ASSIGNED), any());
    }

    @Test
    void assignModerator_alreadyModeratorDoesNothing() {
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(
                membership(MEMBER_ID, ClubMembershipRole.MODERATOR, ClubMembershipStatus.ACCEPTED)));

        clubService.assignModerator(CREATOR_ID, CLUB_ID, MEMBER_ID);

        verify(membershipRepository, never()).save(any(ClubMembership.class));
        verifyNoInteractions(outboxHelper, userRepository);
    }

    @Test
    void removeModerator_changesModeratorRoleToMember() {
        var membership = membership(MEMBER_ID, ClubMembershipRole.MODERATOR, ClubMembershipStatus.ACCEPTED);
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(membership));
        when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));
        when(membershipRepository.save(membership)).thenReturn(membership);

        clubService.removeModerator(CREATOR_ID, CLUB_ID, MEMBER_ID);

        assertThat(membership.getRole()).isEqualTo(ClubMembershipRole.MEMBER);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"),
                eq(EventType.CLUB_MEMBER_MODERATOR_REMOVED), any());
    }

    @Test
    void removeModerator_alreadyMemberDoesNothing() {
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findByClubIdAndUserIdForUpdate(CLUB_ID, MEMBER_ID)).thenReturn(Optional.of(
                membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.ACCEPTED)));

        clubService.removeModerator(CREATOR_ID, CLUB_ID, MEMBER_ID);

        verify(membershipRepository, never()).save(any(ClubMembership.class));
        verifyNoInteractions(outboxHelper, userRepository);
    }

    @Test
    void members_canFilterByStatus() {
        var pageable = PageRequest.of(0, 20);
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.INVITED);
        var response = ClubMembershipResponse.builder().userId(MEMBER_ID).status(ClubMembershipStatus.INVITED).build();
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PRIVATE)));
        when(membershipRepository.findAllByClubIdAndStatusInAndRoleIn(
                CLUB_ID, List.of(ClubMembershipStatus.INVITED),
                List.of(ClubMembershipRole.CREATOR, ClubMembershipRole.MODERATOR, ClubMembershipRole.MEMBER),
                AccountStatus.ACTIVE, pageable))
                .thenReturn(new PageImpl<>(List.of(membership), pageable, 1));
        when(membershipMapper.toResponse(membership)).thenReturn(response);

        var result = clubService.members(CLUB_ID, ClubMembershipStatus.INVITED, null, pageable);

        assertThat(result.getContent()).containsExactly(response);
        verify(membershipRepository).findAllByClubIdAndStatusInAndRoleIn(
                CLUB_ID, List.of(ClubMembershipStatus.INVITED),
                List.of(ClubMembershipRole.CREATOR, ClubMembershipRole.MODERATOR, ClubMembershipRole.MEMBER),
                AccountStatus.ACTIVE, pageable);
    }

    @Test
    void members_canFilterByStatusAndRole() {
        var pageable = PageRequest.of(0, 20);
        var membership = membership(MEMBER_ID, ClubMembershipRole.MODERATOR, ClubMembershipStatus.ACCEPTED);
        var response = ClubMembershipResponse.builder()
                .userId(MEMBER_ID)
                .role(ClubMembershipRole.MODERATOR)
                .status(ClubMembershipStatus.ACCEPTED)
                .build();
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findAllByClubIdAndStatusInAndRoleIn(
                CLUB_ID, List.of(ClubMembershipStatus.ACCEPTED), List.of(ClubMembershipRole.MODERATOR),
                AccountStatus.ACTIVE, pageable))
                .thenReturn(new PageImpl<>(List.of(membership), pageable, 1));
        when(membershipMapper.toResponse(membership)).thenReturn(response);

        var result = clubService.members(CLUB_ID, ClubMembershipStatus.ACCEPTED,
                List.of(ClubMembershipRole.MODERATOR), pageable);

        assertThat(result.getContent()).containsExactly(response);
        verify(membershipRepository).findAllByClubIdAndStatusInAndRoleIn(
                CLUB_ID, List.of(ClubMembershipStatus.ACCEPTED), List.of(ClubMembershipRole.MODERATOR),
                AccountStatus.ACTIVE, pageable);
    }

    @Test
    void members_anyAuthenticatedUserCanList() {
        var pageable = PageRequest.of(0, 20);
        var membership = membership(MEMBER_ID, ClubMembershipRole.MEMBER, ClubMembershipStatus.ACCEPTED);
        var response = ClubMembershipResponse.builder().clubId(CLUB_ID).userId(MEMBER_ID)
                .role(ClubMembershipRole.MEMBER).status(ClubMembershipStatus.ACCEPTED).build();
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.of(club(ClubVisibility.PUBLIC)));
        when(membershipRepository.findAllByClubIdAndStatusInAndRoleIn(
                eq(CLUB_ID), anyList(), anyList(), eq(AccountStatus.ACTIVE), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(membership), pageable, 1));
        when(membershipMapper.toResponse(membership)).thenReturn(response);

        var result = clubService.members(CLUB_ID, null, null, pageable);

        assertThat(result.getContent()).containsExactly(response);
        verify(membershipRepository, never()).existsByClubIdAndUserIdAndStatusAndRoleAndDeletedFalse(
                any(), any(), any(), any());
    }

    @Test
    void updateBanner_publishesClubUpdatedEvent() {
        var club = club(ClubVisibility.PUBLIC);
        when(clubRepository.findById(CLUB_ID)).thenReturn(Optional.of(club));
        when(clubRepository.save(club)).thenReturn(club);

        clubService.updateBanner(CLUB_ID, "banner-1");

        assertThat(club.getBannerRef()).isEqualTo("banner-1");
        verify(outboxHelper).saveOutbox(eq(String.valueOf(CLUB_ID)), eq("club"), eq(EventType.CLUB_UPDATED), any());
    }

    @Test
    void updateBanner_missingOrDeletedClubDoesNothing() {
        when(clubRepository.findById(CLUB_ID)).thenReturn(Optional.empty());
        clubService.updateBanner(CLUB_ID, "banner-1");

        var deletedClub = club(ClubVisibility.PUBLIC);
        deletedClub.setDeleted(true);
        when(clubRepository.findById(CLUB_ID)).thenReturn(Optional.of(deletedClub));
        clubService.updateBanner(CLUB_ID, "banner-2");

        verify(clubRepository, never()).save(any(Club.class));
        verify(outboxHelper, never()).saveOutbox(any(), any(), any(), any());
    }

    @Test
    void get_deletedClubIsNotFound() {
        when(clubRepository.findByIdAndDeletedFalse(CLUB_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> clubService.get(CLUB_ID))
                .isInstanceOf(ClubException.class);
    }

    private Club club(ClubVisibility visibility) {
        return club(CLUB_ID, visibility);
    }

    private Club club(Integer id, ClubVisibility visibility) {
        return Club.builder()
                .id(id)
                .title("Club")
                .visibility(visibility)
                .creatorUserId(CREATOR_ID)
                .build();
    }

    private User user(Integer id) {
        return User.builder()
                .id(id)
                .firstName("First")
                .lastName("Last")
                .email(id + "@example.com")
                .enabled(true)
                .accountLocked(false)
                .build();
    }

    private ClubMembership membership(Integer userId, ClubMembershipRole role, ClubMembershipStatus status) {
        return ClubMembership.builder()
                .id(100 + userId)
                .club(club(ClubVisibility.PUBLIC))
                .user(user(userId))
                .role(role)
                .status(status)
                .build();
    }

    private Tuple memberCount(Integer clubId, Long count) {
        var tuple = mock(Tuple.class);
        when(tuple.get("clubId", Integer.class)).thenReturn(clubId);
        when(tuple.get("memberCount", Long.class)).thenReturn(count);
        return tuple;
    }
}
