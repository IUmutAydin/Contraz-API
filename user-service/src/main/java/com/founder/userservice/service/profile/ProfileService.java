package com.founder.userservice.service.profile;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.userservice.dto.request.profile.ProfileUpdateRequest;
import com.founder.userservice.dto.request.moderation.ModerationReportRequest;
import com.founder.userservice.dto.response.profile.ProfileResponse;
import com.founder.userservice.dto.response.profile.ProfileRelationshipResponse;
import com.founder.userservice.dto.response.moderation.ModerationReportAcceptedResponse;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.entity.moderation.ModerationTargetType;
import com.founder.userservice.event.moderation.ProfileModerationEvidence;
import com.founder.userservice.event.moderation.ProfilePictureModerationEvidence;
import com.founder.userservice.exception.error.moderation.ModerationException;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.event.EventMapper;
import com.founder.userservice.mapper.profile.ProfileMapper;
import com.founder.userservice.repository.profile.UserProfileRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.service.moderation.ModerationReportService;
import com.founder.userservice.service.social.SocialGraphService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.MODERATION_EVIDENCE_FAILED;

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
    private final ObjectMapper objectMapper;
    private final ModerationReportService moderationReportService;

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(Integer userId) {
        User user = userRepository.findByIdAndAccountStatusAndEnabledTrue(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        UserProfile profile = userProfileRepository.findByUserIdAndDeletedFalse(userId)
                .orElseGet(() -> UserProfile.builder().user(user).build());
        return profileMapper.toResponse(profile, ProfileRelationshipResponse.builder().self(true).build());
    }

    @Transactional(readOnly = true)
    public ProfileResponse getPublicProfile(Integer userId, Integer requesterId, Pageable pageable) {
        User user = userRepository.findByIdAndAccountStatusAndEnabledTrue(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        if (!userId.equals(requesterId) && !user.isAccountNonLocked()) {
            throw new UserException(BusinessErrorCodes.USER_NOT_FOUND);
        }
        UserProfile profile = userProfileRepository.findByUserIdAndDeletedFalse(userId)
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
        User user = userRepository.findByIdAndAccountStatusAndEnabledTrue(userId, AccountStatus.ACTIVE)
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
        User user = userRepository.findByIdAndAccountStatusAndEnabledTrue(userId, AccountStatus.ACTIVE)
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

    @Transactional
    public ModerationReportAcceptedResponse report(
            Integer reporterUserId,
            Integer targetUserId,
            ModerationReportRequest request) {
        User user = userRepository.findByIdAndAccountStatusAndEnabledTrue(targetUserId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        UserProfile profile = userProfileRepository.findByUserIdAndDeletedFalse(targetUserId)
                .orElseGet(() -> UserProfile.builder().user(user).build());
        String evidence;
        try {
            evidence = objectMapper.writeValueAsString(new ProfileModerationEvidence(
                    targetUserId,
                    user.getUserNameField(),
                    user.getFirstName(),
                    user.getLastName(),
                    profile.getBio(),
                    profile.getEducation(),
                    profile.getLocation(),
                    profile.getProfilePictureId()));
        } catch (JsonProcessingException exception) {
            throw new ModerationException(MODERATION_EVIDENCE_FAILED, exception);
        }

        var requestId = moderationReportService.createReport(
                reporterUserId,
                ModerationTargetType.PROFILE,
                String.valueOf(targetUserId),
                targetUserId,
                request.reasonCode(),
                request.description(),
                evidence);

        return ModerationReportAcceptedResponse.builder()
                .requestId(requestId)
                .build();
    }

    @Transactional
    public ModerationReportAcceptedResponse reportProfilePicture(
            Integer reporterUserId,
            Integer targetUserId,
            ModerationReportRequest request) {
        User user = userRepository.findByIdAndAccountStatusAndEnabledTrue(targetUserId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        UserProfile profile = userProfileRepository.findByUserIdAndDeletedFalse(targetUserId)
                .orElseThrow(() -> new ModerationException(BusinessErrorCodes.MODERATION_ACTION_INVALID));
        if (profile.getProfilePictureId() == null || profile.getProfilePictureId().isBlank()) {
            throw new ModerationException(BusinessErrorCodes.MODERATION_ACTION_INVALID);
        }

        String evidence;
        try {
            evidence = objectMapper.writeValueAsString(new ProfilePictureModerationEvidence(
                    user.getId(), profile.getProfilePictureId()));
        } catch (JsonProcessingException exception) {
            throw new ModerationException(MODERATION_EVIDENCE_FAILED, exception);
        }

        var requestId = moderationReportService.createReport(
                reporterUserId,
                ModerationTargetType.PROFILE_PICTURE,
                String.valueOf(targetUserId),
                targetUserId,
                request.reasonCode(),
                request.description(),
                evidence);

        return ModerationReportAcceptedResponse.builder()
                .requestId(requestId)
                .build();
    }

}
