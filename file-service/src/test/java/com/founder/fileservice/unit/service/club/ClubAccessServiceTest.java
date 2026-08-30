package com.founder.fileservice.unit.service.club;

import com.founder.fileservice.entity.club.ClubMembershipAccess;
import com.founder.fileservice.exception.error.club.ClubAccessDeniedException;
import com.founder.fileservice.repository.club.ClubMembershipAccessRepository;
import com.founder.fileservice.service.club.ClubAccessService;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClubAccessServiceTest {

    @Mock
    private ClubMembershipAccessRepository repository;

    @InjectMocks
    private ClubAccessService clubAccessService;

    @Test
    void syncMembership_newAccess_savesSnapshot() {
        when(repository.findByClubIdAndUserId(7, 2)).thenReturn(Optional.empty());

        clubAccessService.syncMembership(7, 2, "MEMBER", "ACCEPTED");

        var captor = ArgumentCaptor.forClass(ClubMembershipAccess.class);
        verify(repository).save(captor.capture());
        var saved = captor.getValue();
        assertThat(saved.getClubId()).isEqualTo(7);
        assertThat(saved.getUserId()).isEqualTo(2);
        assertThat(saved.getRole()).isEqualTo("MEMBER");
        assertThat(saved.getStatus()).isEqualTo("ACCEPTED");
    }

    @Test
    void syncMembership_existingAccess_updatesSnapshot() {
        var access = ClubMembershipAccess.builder()
                .id(11)
                .clubId(7)
                .userId(2)
                .role("MEMBER")
                .status("JOIN_REQUESTED")
                .build();
        when(repository.findByClubIdAndUserId(7, 2)).thenReturn(Optional.of(access));

        clubAccessService.syncMembership(7, 2, "MODERATOR", "ACCEPTED");

        verify(repository).save(access);
        assertThat(access.getRole()).isEqualTo("MODERATOR");
        assertThat(access.getStatus()).isEqualTo("ACCEPTED");
    }

    @Test
    void deleteClub_removesAllMembershipSnapshots() {
        clubAccessService.deleteClub(7);

        verify(repository).deleteAllByClubId(7);
    }

    @Test
    void requireManager_acceptedCreatorOrModerator_allowsAccess() {
        when(repository.existsByClubIdAndUserIdAndStatusAndRoleIn(
                eq(7), eq(2), eq("ACCEPTED"), eq(List.of("CREATOR", "MODERATOR"))))
                .thenReturn(true);

        clubAccessService.requireManager(7, 2);
    }

    @Test
    void requireManager_memberOrNonAcceptedMember_deniesAccess() {
        when(repository.existsByClubIdAndUserIdAndStatusAndRoleIn(
                eq(7), eq(2), eq("ACCEPTED"), eq(List.of("CREATOR", "MODERATOR"))))
                .thenReturn(false);

        assertThatThrownBy(() -> clubAccessService.requireManager(7, 2))
                .isInstanceOf(ClubAccessDeniedException.class)
                .hasMessageContaining("club 7");
    }
}
