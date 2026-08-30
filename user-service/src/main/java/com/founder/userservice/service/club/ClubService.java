package com.founder.userservice.service.club;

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
import com.founder.userservice.entity.user.User;
import com.founder.userservice.event.club.ClubDeletedEvent;
import com.founder.userservice.exception.error.club.ClubAccessDeniedException;
import com.founder.userservice.exception.error.club.ClubMembershipConflictException;
import com.founder.userservice.exception.error.club.ClubMembershipNotFoundException;
import com.founder.userservice.exception.error.club.ClubNotFoundException;
import com.founder.userservice.exception.error.user.UserNotFoundException;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.club.ClubEventMapper;
import com.founder.userservice.mapper.club.ClubMapper;
import com.founder.userservice.mapper.club.ClubMembershipMapper;
import com.founder.userservice.repository.club.ClubMembershipRepository;
import com.founder.userservice.repository.club.ClubRepository;
import com.founder.userservice.repository.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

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

    @Transactional
    public ClubResponse create(Integer creatorUserId, ClubCreateRequest request) {
        User creator = activeUser(creatorUserId);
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
        return clubRepository.findAllByDeletedFalse(pageable)
                .map(this::response);
    }

    @Transactional(readOnly = true)
    public ClubResponse get(Integer clubId) {
        return response(activeClub(clubId));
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
            throw new ClubAccessDeniedException("Only the club creator can delete the club");
        }
        club.setDeleted(true);
        clubRepository.save(club);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_DELETED, new ClubDeletedEvent(clubId));
    }

    @Transactional
    public ClubMembershipResponse join(Integer userId, Integer clubId) {
        User user = activeUser(userId);
        Club club = activeClub(clubId);
        ClubMembershipStatus acceptedStatus = club.getVisibility() == ClubVisibility.PUBLIC
                ? ClubMembershipStatus.ACCEPTED : ClubMembershipStatus.JOIN_REQUESTED;
        ClubMembership membership = membershipRepository.findByClubIdAndUserId(clubId, userId).orElse(null);
        if (membership != null) {
            if (membership.getStatus() == ClubMembershipStatus.ACCEPTED) {
                return membershipMapper.toResponse(membership);
            }
            if (membership.getStatus() == ClubMembershipStatus.KICKED
                    || membership.getStatus() == ClubMembershipStatus.INVITED
                    || membership.getStatus() == ClubMembershipStatus.JOIN_REQUESTED) {
                throw new ClubMembershipConflictException("The current membership state does not allow joining");
            }
            membership.setStatus(acceptedStatus);
            membership.setRole(ClubMembershipRole.MEMBER);
        } else {
            membership = ClubMembership.builder()
                    .club(club)
                    .user(user)
                    .role(ClubMembershipRole.MEMBER)
                    .status(acceptedStatus)
                    .build();
        }
        membership = membershipRepository.save(membership);
        if (membership.getStatus() == ClubMembershipStatus.ACCEPTED) {
            outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                    EventType.CLUB_MEMBER_JOINED, eventMapper.toJoinedEvent(membership, club, user, userId));
        } else {
            outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                    EventType.CLUB_MEMBER_JOIN_REQUESTED,
                    eventMapper.toJoinRequestedEvent(membership, club, user, userId,
                            membershipRepository.findUserIdsByClubIdAndStatusAndRoleIn(
                                    clubId, ClubMembershipStatus.ACCEPTED,
                                    List.of(ClubMembershipRole.CREATOR, ClubMembershipRole.MODERATOR))));
        }
        return membershipMapper.toResponse(membership);
    }

    @Transactional
    public void invite(Integer requesterId, Integer clubId, ClubMemberInviteRequest request) {
        User target = activeUser(request.userId());
        Club club = activeClub(clubId);
        requireManager(club, requesterId);
        if (request.userId().equals(club.getCreatorUserId())) {
            throw new ClubMembershipConflictException("The club creator cannot be invited");
        }
        ClubMembershipRole role = request.role() == null ? ClubMembershipRole.MEMBER : request.role();
        if (role == ClubMembershipRole.CREATOR) {
            throw new ClubMembershipConflictException("A membership cannot assign the creator role");
        }
        ClubMembership membership = membershipRepository.findByClubIdAndUserId(clubId, request.userId()).orElse(null);
        if (membership == null) {
            membership = ClubMembership.builder()
                    .club(club)
                    .user(target)
                    .role(role)
                    .status(ClubMembershipStatus.INVITED)
                    .build();
        } else {
            if (membership.getStatus() == ClubMembershipStatus.ACCEPTED
                    || membership.getStatus() == ClubMembershipStatus.KICKED) {
                throw new ClubMembershipConflictException("The current membership state does not allow inviting");
            }
            membership.setRole(role);
            membership.setStatus(ClubMembershipStatus.INVITED);
        }
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_INVITED,
                eventMapper.toInvitedEvent(membership, club, target, requesterId, List.of(request.userId())));
    }

    @Transactional
    public void accept(Integer requesterId, Integer clubId, Integer targetUserId) {
        Club club = activeClub(clubId);
        ClubMembership membership = membership(clubId, targetUserId);
        boolean selfAccept = requesterId.equals(targetUserId)
                && membership.getStatus() == ClubMembershipStatus.INVITED;
        boolean managerAccept = isManager(club, requesterId)
                && membership.getStatus() == ClubMembershipStatus.JOIN_REQUESTED;
        if (!selfAccept && !managerAccept) {
            throw new ClubAccessDeniedException("The membership cannot be accepted by this user");
        }
        User target = activeUser(targetUserId);
        membership.setStatus(ClubMembershipStatus.ACCEPTED);
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_ACCEPTED,
                eventMapper.toAcceptedEvent(membership, club, target, requesterId, List.of(targetUserId)));
    }

    @Transactional
    public void decline(Integer requesterId, Integer clubId, Integer targetUserId) {
        Club club = activeClub(clubId);
        ClubMembership membership = membership(clubId, targetUserId);
        boolean selfDecline = requesterId.equals(targetUserId)
                && membership.getStatus() == ClubMembershipStatus.INVITED;
        boolean managerDecline = isManager(club, requesterId)
                && membership.getStatus() == ClubMembershipStatus.JOIN_REQUESTED;
        if (!selfDecline && !managerDecline) {
            throw new ClubAccessDeniedException("The membership cannot be declined by this user");
        }
        User target = activeUser(targetUserId);
        membership.setStatus(ClubMembershipStatus.DECLINED);
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_DECLINED,
                eventMapper.toDeclinedEvent(membership, club, target, requesterId, List.of(targetUserId)));
    }

    @Transactional
    public void leave(Integer userId, Integer clubId) {
        Club club = activeClub(clubId);
        if (club.getCreatorUserId().equals(userId)) {
            throw new ClubMembershipConflictException("The club creator cannot leave the club");
        }
        ClubMembership membership = membership(clubId, userId);
        if (membership.getStatus() != ClubMembershipStatus.ACCEPTED) {
            throw new ClubMembershipConflictException("Only an accepted member can leave the club");
        }
        User user = activeUser(userId);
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
            throw new ClubMembershipConflictException("The club creator cannot be kicked");
        }
        ClubMembership membership = membership(clubId, targetUserId);
        if (membership.getStatus() != ClubMembershipStatus.ACCEPTED) {
            throw new ClubMembershipConflictException("Only an accepted member can be kicked");
        }
        User target = activeUser(targetUserId);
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
        ClubMembership membership = membership(clubId, targetUserId);
        if (membership.getStatus() != ClubMembershipStatus.KICKED) {
            throw new ClubMembershipConflictException("Only a kicked member can be unkicked");
        }
        User target = activeUser(targetUserId);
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
            throw new ClubMembershipConflictException("The club creator already owns the creator role");
        }
        ClubMembership membership = membership(clubId, targetUserId);
        if (membership.getStatus() != ClubMembershipStatus.ACCEPTED
                || membership.getRole() == ClubMembershipRole.MODERATOR) {
            throw new ClubMembershipConflictException("Only an accepted member can become a moderator");
        }
        User target = activeUser(targetUserId);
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
        ClubMembership membership = membership(clubId, targetUserId);
        if (membership.getRole() != ClubMembershipRole.MODERATOR
                || membership.getStatus() != ClubMembershipStatus.ACCEPTED) {
            throw new ClubMembershipConflictException("Only an accepted moderator can be demoted");
        }
        User target = activeUser(targetUserId);
        membership.setRole(ClubMembershipRole.MEMBER);
        membership = membershipRepository.save(membership);
        outboxHelper.saveOutbox(String.valueOf(clubId), CLUB_AGGREGATE_TYPE,
                EventType.CLUB_MEMBER_MODERATOR_REMOVED,
                eventMapper.toModeratorRemovedEvent(membership, club, target, requesterId, List.of(targetUserId)));
    }

    @Transactional(readOnly = true)
    public Page<ClubMembershipResponse> members(Integer requesterId, Integer clubId,
                                                 ClubMembershipStatus status, Pageable pageable) {
        Club club = activeClub(clubId);
        if (!isManager(club, requesterId)) {
            throw new ClubAccessDeniedException("Only club managers can list memberships");
        }
        List<ClubMembershipStatus> statuses = status == null
                ? List.of(ClubMembershipStatus.INVITED, ClubMembershipStatus.JOIN_REQUESTED,
                ClubMembershipStatus.ACCEPTED, ClubMembershipStatus.DECLINED,
                ClubMembershipStatus.KICKED, ClubMembershipStatus.LEFT)
                : List.of(status);
        return membershipRepository.findAllByClubIdAndStatusIn(clubId, statuses, pageable)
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

    private Club activeClub(Integer clubId) {
        return clubRepository.findByIdAndDeletedFalse(clubId)
                .orElseThrow(() -> new ClubNotFoundException("Club not found with id: " + clubId));
    }

    private ClubMembership membership(Integer clubId, Integer userId) {
        return membershipRepository.findByClubIdAndUserId(clubId, userId)
                .orElseThrow(() -> new ClubMembershipNotFoundException(
                        "Club membership not found for club: " + clubId + " and user: " + userId));
    }

    private User activeUser(Integer userId) {
        return userRepository.findById(userId)
                .filter(user -> user.isEnabled() && !user.isDeleted() && !user.isAccountLocked())
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));
    }

    private void requireManager(Club club, Integer userId) {
        if (!isManager(club, userId)) {
            throw new ClubAccessDeniedException("Only the club creator or an active moderator can manage the club");
        }
    }

    private boolean isManager(Club club, Integer userId) {
        if (club.getCreatorUserId().equals(userId)) {
            return true;
        }
        return membershipRepository.findByClubIdAndUserId(club.getId(), userId)
                .map(membership -> membership.getStatus() == ClubMembershipStatus.ACCEPTED
                        && membership.getRole() == ClubMembershipRole.MODERATOR)
                .orElse(false);
    }

}
