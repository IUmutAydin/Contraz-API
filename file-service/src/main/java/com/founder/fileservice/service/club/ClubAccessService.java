package com.founder.fileservice.service.club;

import com.founder.fileservice.entity.club.ClubMembershipAccess;
import com.founder.fileservice.exception.error.club.ClubException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;
import com.founder.fileservice.repository.club.ClubMembershipAccessRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ClubAccessService {

    private final ClubMembershipAccessRepository repository;

    @Transactional
    public void syncMembership(Integer clubId, Integer userId, String role, String status) {
        var access = repository.findByClubIdAndUserId(clubId, userId)
                .orElseGet(() -> ClubMembershipAccess.builder()
                        .clubId(clubId)
                        .userId(userId)
                        .build());
        access.setRole(role);
        access.setStatus(status);
        repository.save(access);
    }

    @Transactional
    public void deleteClub(Integer clubId) {
        repository.deleteAllByClubId(clubId);
    }

    @Transactional(readOnly = true)
    public void requireManager(Integer clubId, Integer userId) {
        boolean allowed = repository.existsByClubIdAndUserIdAndStatusAndRoleIn(
                clubId, userId, "ACCEPTED", List.of("CREATOR", "MODERATOR"));
        if (!allowed) {
            throw new ClubException(BusinessErrorCodes.CLUB_ACCESS_FORBIDDEN);
        }
    }

    @Transactional(readOnly = true)
    public Integer findCreatorUserId(Integer clubId) {
        return repository.findByClubIdAndStatusAndRoleAndDeletedFalse(clubId, "ACCEPTED", "CREATOR")
                .map(ClubMembershipAccess::getUserId)
                .orElse(null);
    }
}
