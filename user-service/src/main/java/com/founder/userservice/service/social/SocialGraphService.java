package com.founder.userservice.service.social;

import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.social.BlockRelation;
import com.founder.userservice.entity.social.FollowRelation;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.exception.error.social.SocialException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.event.social.UserBlockedEvent;
import com.founder.userservice.event.social.UserFollowedEvent;
import com.founder.userservice.event.social.UserUnblockedEvent;
import com.founder.userservice.event.social.UserUnfollowedEvent;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.user.UserMapper;
import com.founder.userservice.repository.social.BlockRelationRepository;
import com.founder.userservice.repository.social.FollowRelationRepository;
import com.founder.userservice.repository.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.founder.userservice.dto.response.user.UserSearchResponse;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class SocialGraphService {

    private static final String SOCIAL_AGGREGATE_TYPE = "social";

    private final UserRepository userRepository;
    private final FollowRelationRepository followRelationRepository;
    private final BlockRelationRepository blockRelationRepository;
    private final OutboxHelper outboxHelper;
    private final UserMapper userMapper;

    @Transactional
    public void follow(Integer requesterId, Integer targetId) {
        if (requesterId.equals(targetId)) {
            throw new SocialException(BusinessErrorCodes.SOCIAL_SELF_INTERACTION);
        }
        userRepository.findById(targetId)
                .filter(user -> user.isEnabled() && user.isActive())
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        if (blockRelationRepository.existsActiveRelation(requesterId, targetId)
                || blockRelationRepository.existsActiveRelation(targetId, requesterId)) {
            throw new SocialException(BusinessErrorCodes.SOCIAL_INTERACTION_BLOCKED);
        }
        var relation = followRelationRepository.findActiveRelation(requesterId, targetId)
                .orElseGet(() -> FollowRelation.builder()
                        .followerUser(userRepository.findById(requesterId).orElseThrow())
                        .followedUser(userRepository.findById(targetId).orElseThrow())
                        .build());
        if (relation.getId() != null) {
            return;
        }
        followRelationRepository.save(relation);
        var sourceUser = relation.getFollowerUser();
        saveSocialEvent(requesterId, targetId, EventType.USER_FOLLOWED,
                new UserFollowedEvent(requesterId, targetId, Instant.now(),
                        sourceUser.getFirstName(), sourceUser.getLastName(), sourceUser.getUserNameField(),
                        sourceUser.getProfile() == null ? null : sourceUser.getProfile().getProfilePictureId()));
    }

    @Transactional
    public void unfollow(Integer requesterId, Integer targetId) {
        if (requesterId.equals(targetId)) {
            throw new SocialException(BusinessErrorCodes.SOCIAL_SELF_INTERACTION);
        }
        followRelationRepository.findActiveRelation(requesterId, targetId)
                .ifPresent(relation -> {
                    followRelationRepository.delete(relation);
                    var sourceUser = relation.getFollowerUser();
                    saveSocialEvent(requesterId, targetId, EventType.USER_UNFOLLOWED,
                            new UserUnfollowedEvent(requesterId, targetId, Instant.now(),
                                    sourceUser.getFirstName(), sourceUser.getLastName(), sourceUser.getUserNameField(),
                                    sourceUser.getProfile() == null ? null : sourceUser.getProfile().getProfilePictureId()));
                });
    }

    @Transactional
    public void removeFollower(Integer requesterId, Integer followerId) {
        if (requesterId.equals(followerId)) {
            throw new SocialException(BusinessErrorCodes.SOCIAL_SELF_INTERACTION);
        }
        followRelationRepository.findActiveRelation(followerId, requesterId)
                .ifPresent(relation -> {
                    followRelationRepository.delete(relation);
                    var sourceUser = relation.getFollowerUser();
                    saveSocialEvent(followerId, requesterId, EventType.USER_UNFOLLOWED,
                            new UserUnfollowedEvent(followerId, requesterId, Instant.now(),
                                    sourceUser.getFirstName(), sourceUser.getLastName(), sourceUser.getUserNameField(),
                                    sourceUser.getProfile() == null ? null : sourceUser.getProfile().getProfilePictureId()));
                });
    }

    @Transactional(readOnly = true)
    public Page<UserSearchResponse> getFollowing(Integer userId, Pageable pageable) {
        var pagination = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return followRelationRepository.findFollowingUsers(userId, AccountStatus.ACTIVE, pagination)
                .map(userMapper::toSearchResponse);
    }

    @Transactional(readOnly = true)
    public Page<UserSearchResponse> getFollowers(Integer userId, Pageable pageable) {
        var pagination = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return followRelationRepository.findFollowerUsers(userId, AccountStatus.ACTIVE, pagination)
                .map(userMapper::toSearchResponse);
    }

    @Transactional(readOnly = true)
    public Page<UserSearchResponse> getBlockedUsers(Integer userId, Pageable pageable) {
        var pagination = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return blockRelationRepository.findBlockedUsers(userId, AccountStatus.ACTIVE, pagination)
                .map(userMapper::toSearchResponse);
    }

    @Transactional
    public void block(Integer requesterId, Integer targetId) {
        if (requesterId.equals(targetId)) {
            throw new SocialException(BusinessErrorCodes.SOCIAL_SELF_INTERACTION);
        }
        userRepository.findById(targetId)
                .filter(user -> user.isEnabled() && user.isActive())
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        var relation = blockRelationRepository.findActiveRelation(requesterId, targetId)
                .orElseGet(() -> BlockRelation.builder()
                        .blockerUser(userRepository.findById(requesterId).orElseThrow())
                        .blockedUser(userRepository.findById(targetId).orElseThrow())
                        .build());
        if (relation.getId() != null) {
            return;
        }
        blockRelationRepository.save(relation);
        followRelationRepository.findActiveRelation(requesterId, targetId)
                .ifPresent(followRelation -> {
                    followRelationRepository.delete(followRelation);
                    var sourceUser = followRelation.getFollowerUser();
                    saveSocialEvent(requesterId, targetId, EventType.USER_UNFOLLOWED,
                            new UserUnfollowedEvent(requesterId, targetId, Instant.now(),
                                    sourceUser.getFirstName(), sourceUser.getLastName(), sourceUser.getUserNameField(),
                                    sourceUser.getProfile() == null ? null : sourceUser.getProfile().getProfilePictureId()));
                });
        followRelationRepository.findActiveRelation(targetId, requesterId)
                .ifPresent(followRelation -> {
                    followRelationRepository.delete(followRelation);
                    var sourceUser = followRelation.getFollowerUser();
                    saveSocialEvent(targetId, requesterId, EventType.USER_UNFOLLOWED,
                            new UserUnfollowedEvent(targetId, requesterId, Instant.now(),
                                    sourceUser.getFirstName(), sourceUser.getLastName(), sourceUser.getUserNameField(),
                                    sourceUser.getProfile() == null ? null : sourceUser.getProfile().getProfilePictureId()));
                });
        var sourceUser = relation.getBlockerUser();
        saveSocialEvent(requesterId, targetId, EventType.USER_BLOCKED,
                new UserBlockedEvent(requesterId, targetId, Instant.now(),
                        sourceUser.getFirstName(), sourceUser.getLastName(), sourceUser.getUserNameField(),
                        sourceUser.getProfile() == null ? null : sourceUser.getProfile().getProfilePictureId()));
    }

    @Transactional
    public void unblock(Integer requesterId, Integer targetId) {
        if (requesterId.equals(targetId)) {
            throw new SocialException(BusinessErrorCodes.SOCIAL_SELF_INTERACTION);
        }
        blockRelationRepository.findActiveRelation(requesterId, targetId)
                .ifPresent(relation -> {
                    blockRelationRepository.delete(relation);
                    var sourceUser = relation.getBlockerUser();
                    saveSocialEvent(requesterId, targetId, EventType.USER_UNBLOCKED,
                            new UserUnblockedEvent(requesterId, targetId, Instant.now(),
                                    sourceUser.getFirstName(), sourceUser.getLastName(), sourceUser.getUserNameField(),
                                    sourceUser.getProfile() == null ? null : sourceUser.getProfile().getProfilePictureId()));
                });
    }

    @Transactional(readOnly = true)
    public boolean isFollowing(Integer requesterId, Integer targetId) {
        return followRelationRepository.existsActiveRelation(requesterId, targetId);
    }

    @Transactional(readOnly = true)
    public boolean isBlocking(Integer requesterId, Integer targetId) {
        return blockRelationRepository.existsActiveRelation(requesterId, targetId);
    }

    private void saveSocialEvent(Integer sourceUserId, Integer targetUserId,
                                 EventType eventType, Object payload) {
        var lowerUserId = Math.min(sourceUserId, targetUserId);
        var higherUserId = Math.max(sourceUserId, targetUserId);
        outboxHelper.saveOutbox(lowerUserId + ":" + higherUserId,
                SOCIAL_AGGREGATE_TYPE, eventType, payload);
    }

}
