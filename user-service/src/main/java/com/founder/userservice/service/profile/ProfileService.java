package com.founder.userservice.service.profile;

import com.founder.userservice.dto.request.profile.ProfileUpdateRequest;
import com.founder.userservice.dto.response.profile.ProfileResponse;
import com.founder.userservice.dto.response.profile.ProfileRelationshipResponse;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.event.EventMapper;
import com.founder.userservice.mapper.profile.ProfileMapper;
import com.founder.userservice.repository.profile.UserProfileRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.service.social.SocialGraphService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private static final int PROFILE_SOCIAL_PAGE_SIZE = 20;

    private final UserProfileRepository userProfileRepository;
    private final UserRepository userRepository;
    private final ProfileMapper profileMapper;
    private final EventMapper eventMapper;
    private final OutboxHelper outboxHelper;
    private final SocialGraphService socialGraphService;

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseGet(() -> UserProfile.builder().user(user).build());
        return profileMapper.toResponse(profile, ProfileRelationshipResponse.builder().self(true).build());
    }

    @Transactional(readOnly = true)
    public ProfileResponse getPublicProfile(Integer userId, Integer requesterId, Pageable pageable) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseGet(() -> UserProfile.builder().user(user).build());
        if (requesterId != null && !userId.equals(requesterId)
                && socialGraphService.isBlocking(userId, requesterId)) {
            return profileMapper.toRestrictedResponse(profile);
        }
        var relationship = ProfileRelationshipResponse.builder()
                .self(userId.equals(requesterId))
                .following(!userId.equals(requesterId) && socialGraphService.isFollowing(requesterId, userId))
                .followedBy(!userId.equals(requesterId) && socialGraphService.isFollowing(userId, requesterId))
                .blocking(!userId.equals(requesterId) && socialGraphService.isBlocking(requesterId, userId))
                .blockedBy(!userId.equals(requesterId) && socialGraphService.isBlocking(userId, requesterId))
                .build();
        var profilePageable = PageRequest.of(pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), PROFILE_SOCIAL_PAGE_SIZE));
        var followers = socialGraphService.getFollowers(userId, profilePageable);
        var following = socialGraphService.getFollowing(userId, profilePageable);
        return profileMapper.toResponse(profile, relationship, followers, following);
    }

    @Transactional
    public ProfileResponse updateProfile(Integer userId, ProfileUpdateRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));

        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseGet(() -> {
                    UserProfile newProfile = UserProfile.builder().user(user).build();
                    return userProfileRepository.save(newProfile);
                });

        profileMapper.updateFromRequest(request, profile);
        profile = userProfileRepository.save(profile);

        outboxHelper.saveOutbox(String.valueOf(userId), "user", EventType.PROFILE_UPDATED,
                eventMapper.toProfileUpdatedEvent(profile));
        return profileMapper.toResponse(profile);
    }

    @Transactional
    public void updateProfilePicture(Integer userId, String profilePictureUrl) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseGet(() -> {
                    UserProfile newProfile = UserProfile.builder().user(user).build();
                    return userProfileRepository.save(newProfile);
                });
        profile.setProfilePictureId(profilePictureUrl);
        profile = userProfileRepository.save(profile);
        outboxHelper.saveOutbox(String.valueOf(userId), "user", EventType.PROFILE_UPDATED,
                eventMapper.toProfileUpdatedEvent(profile));
    }
}
