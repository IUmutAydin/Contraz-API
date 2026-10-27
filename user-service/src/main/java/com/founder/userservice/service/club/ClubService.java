package com.founder.userservice.service.club;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.userservice.dto.request.moderation.ModerationReportRequest;
import com.founder.userservice.dto.request.club.ClubCreateRequest;
import com.founder.userservice.dto.request.club.ClubMemberInviteRequest;
import com.founder.userservice.dto.request.club.ClubUpdateRequest;
import com.founder.userservice.dto.response.club.ClubMembershipContextResponse;
import com.founder.userservice.dto.response.club.ClubMembershipResponse;
import com.founder.userservice.dto.response.club.ClubResponse;
import com.founder.userservice.dto.response.moderation.ModerationReportAcceptedResponse;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import com.founder.userservice.entity.club.Club;
import com.founder.userservice.entity.club.ClubMembership;
import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import com.founder.userservice.entity.club.ClubVisibility;
import com.founder.userservice.entity.moderation.ModerationTargetType;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.event.club.ClubDeletedEvent;
import com.founder.userservice.event.moderation.ClubModerationEvidence;
import com.founder.userservice.event.moderation.ClubBannerModerationEvidence;
import com.founder.userservice.exception.error.club.ClubException;
import com.founder.userservice.exception.error.moderation.ModerationException;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.club.ClubEventMapper;
import com.founder.userservice.mapper.club.ClubMapper;
import com.founder.userservice.mapper.club.ClubMembershipMapper;
import com.founder.userservice.repository.club.ClubMembershipRepository;
import com.founder.userservice.repository.club.ClubRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.service.moderation.ModerationReportService;
import com.founder.userservice.service.user.UserService;
import jakarta.persistence.Tuple;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.MODERATION_EVIDENCE_FAILED;

@Service
@RequiredArgsConstructor
public class ClubService {

    private static final String CLUB_AGGREGATE_TYPE = "club";

    private final ClubRepository clubRepository;
    private final ClubMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final ClubMapper clubMapper;
    private final ClubMembershipMapper membershipMapper;
    private final ClubEventMapper eventMapper;
    private final OutboxHelper outboxHelper;
    private final ObjectMapper objectMapper;
    private final ModerationReportService moderationReportService;
    private final UserService userService;

    @Transactional
    public ClubResponse create(Integer creatorUserId, ClubCreateRequest request) {
        User creator = user(creatorUserId);
        Club club = Club.builder()
                .title(request.title())
                .description(request.description())
                .rules(request.rules())
                .visibility(request.visibility())
                .creatorUserId(creatorUserId)
                .build();
        club = clubRepository.save(club);

        ClubMembership membership = ClubMembership.builder()
                .club(club)
                .user(creator)
                .role(ClubMembershipRole.CREATOR)
                .status(ClubMembershipStatus.ACCEPTED)
                .build();
        membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(club.getId()), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_CREATED, eventMapper.toCreatedEvent(club));
        outboxHelper.saveOutbox(String.valueOf(club.getId()), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_JOINED,
                eventMapper.toJoinedEvent(membership, club, creator, creatorUserId));
        return response(club);
    }

    @Transactional(readOnly = true)
    public Page<ClubResponse> list(Pageable pageable) {
        if (isMemberCountSort(pageable)) return popular("", pageable);
        return responses(clubRepository.findAllByDeletedFalse(pageable));
    }

    @Transactional(readOnly = true)
    public Page<ClubResponse> search(String query, Pageable pageable) {
        var trimmedQuery = query.trim();
        if (isMemberCountSort(pageable)) return popular(trimmedQuery, pageable);
        return responses(clubRepository.searchActiveClubs(trimmedQuery, pageable));
    }

    @Transactional(readOnly = true)
    public Page<ClubResponse> participated(Integer userId, ClubMembershipRole role, Pageable pageable) {
        if (pageable.getSort().getOrderFor("memberCount") != null) {
            throw new ClubException(BusinessErrorCodes.INVALID_PARAMETER);
        }
        var roles = role == null ? EnumSet.allOf(ClubMembershipRole.class) : EnumSet.of(role);
        return responses(membershipRepository.findParticipatedClubs(
                userId, ClubMembershipStatus.ACCEPTED, roles, AccountStatus.ACTIVE, pageable));
    }

    @Transactional(readOnly = true)
    public ClubResponse get(Integer clubId) {
        return response(activeClub(clubId));
    }

    @Transactional(readOnly = true)
    public Optional<ClubMembershipContextResponse> currentMembership(Integer clubId, Integer userId) {
        activeClub(clubId);
        return membershipRepository.findByClubIdAndUserIdAndDeletedFalse(clubId, userId)
                .map(membershipMapper::toContextResponse);
    }

    @Transactional
    public ModerationReportAcceptedResponse report(
            Integer reporterUserId,
            Integer clubId,
            ModerationReportRequest request) {
        var club = activeClub(clubId);
        String evidence;
        try {
            evidence = objectMapper.writeValueAsString(new ClubModerationEvidence(
                    club.getId(),
                    club.getTitle(),
                    club.getDescription(),
                    club.getRules(),
                    club.getBannerRef(),
                    club.getVisibility(),
                    club.getCreatorUserId()));
        } catch (JsonProcessingException exception) {
            throw new ModerationException(MODERATION_EVIDENCE_FAILED, exception);
        }

        var requestId = moderationReportService.createReport(
                reporterUserId,
                ModerationTargetType.CLUB,
                String.valueOf(clubId),
                club.getCreatorUserId(),
                request.reasonCode(),
                request.description(),
                evidence);

        return ModerationReportAcceptedResponse.builder()
                .requestId(requestId)
                .build();
    }

    @Transactional
    public ModerationReportAcceptedResponse reportBanner(
            Integer reporterUserId,
            Integer clubId,
            ModerationReportRequest request) {
        var club = activeClub(clubId);
        if (club.getBannerRef() == null || club.getBannerRef().isBlank()) {
            throw new ModerationException(BusinessErrorCodes.MODERATION_ACTION_INVALID);
        }

        String evidence;
        try {
            evidence = objectMapper.writeValueAsString(new ClubBannerModerationEvidence(
                    club.getId(), club.getBannerRef(), club.getCreatorUserId()));
        } catch (JsonProcessingException exception) {
            throw new ModerationException(MODERATION_EVIDENCE_FAILED, exception);
        }

        var requestId = moderationReportService.createReport(
                reporterUserId,
                ModerationTargetType.CLUB_BANNER,
                String.valueOf(clubId),
                club.getCreatorUserId(),
                request.reasonCode(),
                request.description(),
                evidence);

        return ModerationReportAcceptedResponse.builder()
                .requestId(requestId)
                .build();
    }

    @Transactional
    public ClubResponse update(Integer requesterId, Integer clubId, ClubUpdateRequest request) {
        Club club = activeClub(clubId);
        requireManager(club, requesterId);
        club.setTitle(request.title());
        club.setDescription(request.description());
        club.setRules(request.rules());
        club.setVisibility(request.visibility());
        club = clubRepository.save(club);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_UPDATED, eventMapper.toUpdatedEvent(club));
        return response(club);
    }

    @Transactional
    public void delete(Integer requesterId, Integer clubId) {
        Club club = activeClub(clubId);
        if (!club.getCreatorUserId().equals(requesterId)) {
            throw new ClubException(BusinessErrorCodes.CLUB_ACCESS_FORBIDDEN);
        }
        club.setDeleted(true);
        clubRepository.save(club);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_DELETED, ClubDeletedEvent.builder().clubId(clubId).build());
    }

    @Transactional
    public void deleteByAdmin(Integer clubId) {
        Club club = findClub(clubId);
        if (club.isDeleted()) {
            return;
        }
        club.setDeleted(true);
        clubRepository.save(club);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_DELETED, ClubDeletedEvent.builder().clubId(clubId).build());
    }

    @Transactional
    public void restore(Integer clubId) {
        Club club = findClub(clubId);
        if (!club.isDeleted()) {
            return;
        }
        club.setDeleted(false);
        clubRepository.save(club);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_UPDATED, eventMapper.toUpdatedEvent(club));
    }

    @Transactional
    public ClubMembershipResponse join(Integer userId, Integer clubId) {
        Club club = activeClub(clubId);
        boolean creator = club.getCreatorUserId().equals(userId);
        ClubMembershipStatus status = resolveJoinStatus(club, creator);
        User user = user(userId);
        var existing = membershipRepository.findByClubIdAndUserIdForUpdate(clubId, userId);
        if (existing.isPresent()) {
            var membership = existing.get();
            if (membership.getStatus() == ClubMembershipStatus.KICKED) {
                throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
            }
            if (membership.getStatus() == ClubMembershipStatus.JOIN_REQUESTED) {
                return membershipMapper.toResponse(membership);
            }
            if (membership.getStatus() == ClubMembershipStatus.ACCEPTED) {
                return membershipMapper.toResponse(membership);
            }
            membership.setStatus(status);
            membership.setRole(creator ? ClubMembershipRole.CREATOR : ClubMembershipRole.MEMBER);
            return saveMembership(membership, club, user, userId, status);
        }
        var membership = ClubMembership.builder()
                .club(club)
                .user(user)
                .role(creator ? ClubMembershipRole.CREATOR : ClubMembershipRole.MEMBER)
                .status(status)
                .build();
        return saveMembership(membership, club, user, userId, status);
    }

    @Transactional
    public ClubMembershipResponse invite(Integer requesterId, Integer clubId, ClubMemberInviteRequest request) {
        User target = user(request.userId());
        Club club = activeClub(clubId);
        requireManager(club, requesterId);
        if (request.userId().equals(club.getCreatorUserId())) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        ClubMembership membership = membershipRepository.findByClubIdAndUserIdForUpdate(clubId, request.userId()).orElse(null);
        if (membership == null) {
            membership = ClubMembership.builder()
                    .club(club)
                    .user(target)
                    .role(ClubMembershipRole.MEMBER)
                    .status(ClubMembershipStatus.INVITED)
                    .build();
        } else {
            if (membership.getStatus() == ClubMembershipStatus.ACCEPTED
                    || membership.getStatus() == ClubMembershipStatus.KICKED) {
                throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
            }
            if (membership.getStatus() == ClubMembershipStatus.INVITED) {
                return membershipMapper.toResponse(membership);
            }
            membership.setRole(ClubMembershipRole.MEMBER);
            membership.setStatus(ClubMembershipStatus.INVITED);
        }
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_INVITED,
                eventMapper.toInvitedEvent(membership, club, target, requesterId, List.of(request.userId())));
        return membershipMapper.toResponse(membership);
    }

    @Transactional(readOnly = true)
    public Page<UserSearchResponse> searchInviteCandidates(Integer requesterId, Integer clubId,
                                                           String query, Pageable pageable) {
        Club club = activeClub(clubId);
        requireManager(club, requesterId);
        return userService.searchUsersForClubInvite(
                clubId, requesterId, club.getCreatorUserId(), query, pageable);
    }

    @Transactional
    public ClubMembershipResponse accept(Integer clubId, Integer userId) {
        ClubMembership membership = lockedMembership(clubId, userId);
        if (membership.getStatus() == ClubMembershipStatus.ACCEPTED) {
            return membershipMapper.toResponse(membership);
        }
        if (membership.getStatus() != ClubMembershipStatus.INVITED) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        Club club = activeClub(clubId);
        User target = user(userId);
        membership.setRole(ClubMembershipRole.MEMBER);
        membership.setStatus(ClubMembershipStatus.ACCEPTED);
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_ACCEPTED,
                eventMapper.toAcceptedEvent(membership, club, target, userId, List.of(userId)));
        return membershipMapper.toResponse(membership);
    }

    @Transactional
    public ClubMembershipResponse approve(Integer clubId, Integer targetUserId, Integer approverId) {
        Club club = activeClub(clubId);
        requireManager(club, approverId);
        ClubMembership membership = lockedMembership(clubId, targetUserId);
        if (membership.getStatus() == ClubMembershipStatus.ACCEPTED) {
            return membershipMapper.toResponse(membership);
        }
        if (membership.getStatus() != ClubMembershipStatus.JOIN_REQUESTED) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        User target = user(targetUserId);
        membership.setRole(ClubMembershipRole.MEMBER);
        membership.setStatus(ClubMembershipStatus.ACCEPTED);
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_ACCEPTED,
                eventMapper.toAcceptedEvent(membership, club, target, approverId, List.of(targetUserId)));
        return membershipMapper.toResponse(membership);
    }

    @Transactional
    public void decline(Integer clubId, Integer userId) {
        ClubMembership membership = lockedMembership(clubId, userId);
        if (membership.getStatus() == ClubMembershipStatus.DECLINED) {
            return;
        }
        if (membership.getStatus() != ClubMembershipStatus.INVITED) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        Club club = activeClub(clubId);
        User target = user(userId);
        membership.setRole(ClubMembershipRole.MEMBER);
        membership.setStatus(ClubMembershipStatus.DECLINED);
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_DECLINED,
                eventMapper.toDeclinedEvent(membership, club, target, userId,
                        membershipRepository.findUserIdsByClubIdAndStatusAndRoleIn(
                                clubId, ClubMembershipStatus.ACCEPTED,
                                List.of(ClubMembershipRole.CREATOR, ClubMembershipRole.MODERATOR))));
    }

    @Transactional
    public void leave(Integer userId, Integer clubId) {
        Club club = activeClub(clubId);
        if (club.getCreatorUserId().equals(userId)) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        ClubMembership membership = lockedMembership(clubId, userId);
        if (membership.getStatus() == ClubMembershipStatus.LEFT) {
            return;
        }
        if (membership.getStatus() != ClubMembershipStatus.ACCEPTED) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        User user = user(userId);
        membership.setRole(ClubMembershipRole.MEMBER);
        membership.setStatus(ClubMembershipStatus.LEFT);
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_LEFT, eventMapper.toLeftEvent(membership, club, user, userId));
    }

    @Transactional
    public void kick(Integer requesterId, Integer clubId, Integer targetUserId) {
        Club club = activeClub(clubId);
        requireManager(club, requesterId);
        if (club.getCreatorUserId().equals(targetUserId)) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        ClubMembership membership = lockedMembership(clubId, targetUserId);
        if (membership.getStatus() != ClubMembershipStatus.ACCEPTED) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        User target = user(targetUserId);
        membership.setRole(ClubMembershipRole.MEMBER);
        membership.setStatus(ClubMembershipStatus.KICKED);
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_KICKED,
                eventMapper.toKickedEvent(membership, club, target, requesterId, List.of(targetUserId)));
    }

    @Transactional
    public void unkick(Integer requesterId, Integer clubId, Integer targetUserId) {
        Club club = activeClub(clubId);
        requireManager(club, requesterId);
        ClubMembership membership = lockedMembership(clubId, targetUserId);
        if (membership.getStatus() != ClubMembershipStatus.KICKED) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        User target = user(targetUserId);
        membership.setRole(ClubMembershipRole.MEMBER);
        membership.setStatus(ClubMembershipStatus.LEFT);
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_UNKICKED,
                eventMapper.toUnkickedEvent(membership, club, target, requesterId));
    }

    @Transactional
    public void assignModerator(Integer requesterId, Integer clubId, Integer targetUserId) {
        Club club = activeClub(clubId);
        requireManager(club, requesterId);
        if (club.getCreatorUserId().equals(targetUserId)) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        ClubMembership membership = lockedMembership(clubId, targetUserId);
        if (membership.getStatus() != ClubMembershipStatus.ACCEPTED) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        if (membership.getRole() == ClubMembershipRole.MODERATOR) {
            return;
        }
        User target = user(targetUserId);
        membership.setRole(ClubMembershipRole.MODERATOR);
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_MODERATOR_ASSIGNED,
                eventMapper.toModeratorAssignedEvent(membership, club, target, requesterId, List.of(targetUserId)));
    }

    @Transactional
    public void removeModerator(Integer requesterId, Integer clubId, Integer targetUserId) {
        Club club = activeClub(clubId);
        requireManager(club, requesterId);
        ClubMembership membership = lockedMembership(clubId, targetUserId);
        if (membership.getStatus() != ClubMembershipStatus.ACCEPTED) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        if (membership.getRole() == ClubMembershipRole.MEMBER) {
            return;
        }
        if (membership.getRole() != ClubMembershipRole.MODERATOR) {
            throw new ClubException(BusinessErrorCodes.MEMBERSHIP_CONFLICT);
        }
        User target = user(targetUserId);
        membership.setRole(ClubMembershipRole.MEMBER);
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_MODERATOR_REMOVED,
                eventMapper.toModeratorRemovedEvent(membership, club, target, requesterId, List.of(targetUserId)));
    }

    @Transactional(readOnly = true)
    public Page<ClubMembershipResponse> members(Integer clubId,
                                                ClubMembershipStatus status,
                                                List<ClubMembershipRole> roles,
                                                Pageable pageable) {
        activeClub(clubId);
        List<ClubMembershipStatus> statuses = status == null
                ? List.of(ClubMembershipStatus.INVITED, ClubMembershipStatus.JOIN_REQUESTED,
                ClubMembershipStatus.ACCEPTED, ClubMembershipStatus.DECLINED,
                ClubMembershipStatus.KICKED, ClubMembershipStatus.LEFT)
                : List.of(status);
        List<ClubMembershipRole> filterRoles = roles == null || roles.isEmpty()
                ? List.of(ClubMembershipRole.CREATOR, ClubMembershipRole.MODERATOR, ClubMembershipRole.MEMBER)
                : roles;
        return membershipRepository.findAllByClubIdAndStatusInAndRoleIn(
                        clubId, statuses, filterRoles, AccountStatus.ACTIVE, pageable)
                .map(membershipMapper::toResponse);
    }

    @Transactional
    public void updateBanner(Integer clubId, String bannerRef) {
        var club = clubRepository.findById(clubId).orElse(null);
        if (club == null || club.isDeleted()) return;
        club.setBannerRef(bannerRef);
        clubRepository.save(club);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_UPDATED, eventMapper.toUpdatedEvent(club));
    }

    private ClubResponse response(Club club) {
        return clubMapper.toResponse(club,
                membershipRepository.countByClubIdAndStatus(club.getId(), ClubMembershipStatus.ACCEPTED));
    }

    private Page<ClubResponse> responses(Page<Club> clubs) {
        var clubIds = clubs.getContent().stream().map(Club::getId).toList();
        if (clubIds.isEmpty()) return clubs.map(club -> clubMapper.toResponse(club, 0L));

        Map<Integer, Long> memberCounts = membershipRepository
                .countMembersByClubIdsAndStatus(clubIds, ClubMembershipStatus.ACCEPTED)
                .stream()
                .collect(Collectors.toMap(
                        row -> row.get("clubId", Integer.class),
                        row -> row.get("memberCount", Long.class)));
        return clubs.map(club -> clubMapper.toResponse(club, memberCounts.getOrDefault(club.getId(), 0L)));
    }

    private boolean isMemberCountSort(Pageable pageable) {
        var order = pageable.getSort().getOrderFor("memberCount");
        if (order == null) return false;
        if (!order.isDescending() || pageable.getSort().stream().count() != 1) {
            throw new ClubException(BusinessErrorCodes.INVALID_PARAMETER);
        }
        return true;
    }

    private Page<ClubResponse> popular(String query, Pageable pageable) {
        var unsortedPageable = pageable.isPaged()
                ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())
                : Pageable.unpaged();
        return clubRepository.findActiveClubsByMemberCount(
                query, ClubMembershipStatus.ACCEPTED, unsortedPageable)
                .map(row -> clubMapper.toResponse(
                        row.get("club", Club.class), row.get("memberCount", Long.class)));
    }

    private ClubMembershipResponse saveMembership(ClubMembership membership,
                                                   Club club,
                                                   User user,
                                                   Integer actorUserId,
                                                   ClubMembershipStatus status) {
        membershipRepository.save(membership);
        if (status == ClubMembershipStatus.ACCEPTED) {
            outboxHelper.saveOutbox(String.valueOf(club.getId()), CLUB_AGGREGATE_TYPE,
                    EventType.CLUB_MEMBER_JOINED,
                    eventMapper.toJoinedEvent(membership, club, user, actorUserId));
        } else {
            outboxHelper.saveOutbox(String.valueOf(club.getId()), CLUB_AGGREGATE_TYPE,
                    EventType.CLUB_MEMBER_JOIN_REQUESTED,
                    eventMapper.toJoinRequestedEvent(membership, club, user, actorUserId,
                            membershipRepository.findUserIdsByClubIdAndStatusAndRoleIn(
                                    club.getId(), ClubMembershipStatus.ACCEPTED,
                                    List.of(ClubMembershipRole.CREATOR, ClubMembershipRole.MODERATOR))));
        }
        return membershipMapper.toResponse(membership);
    }

    private ClubMembershipStatus resolveJoinStatus(Club club, boolean creator) {
        return creator || club.getVisibility() == ClubVisibility.PUBLIC
                ? ClubMembershipStatus.ACCEPTED : ClubMembershipStatus.JOIN_REQUESTED;
    }

    private Club activeClub(Integer clubId) {
        return clubRepository.findByIdAndDeletedFalse(clubId)
                .orElseThrow(() -> new ClubException(BusinessErrorCodes.CLUB_NOT_FOUND));
    }

    private Club findClub(Integer clubId) {
        return clubRepository.findById(clubId)
                .orElseThrow(() -> new ClubException(BusinessErrorCodes.CLUB_NOT_FOUND));
    }

    private ClubMembership lockedMembership(Integer clubId, Integer userId) {
        return membershipRepository.findByClubIdAndUserIdForUpdate(clubId, userId)
                .orElseThrow(() -> new ClubException(BusinessErrorCodes.MEMBERSHIP_NOT_FOUND));
    }

    private User user(Integer userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
    }

    private void requireManager(Club club, Integer userId) {
        if (!club.getCreatorUserId().equals(userId)
                && !membershipRepository.existsByClubIdAndUserIdAndStatusAndRoleAndDeletedFalse(
                club.getId(), userId, ClubMembershipStatus.ACCEPTED, ClubMembershipRole.MODERATOR)) {
            throw new ClubException(BusinessErrorCodes.CLUB_ACCESS_FORBIDDEN);
        }
    }

}
