package com.founder.userservice.unit.service.profile;

import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.dto.response.profile.ProfileResponse;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.event.profile.ProfileUpdatedEvent;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.event.EventMapper;
import com.founder.userservice.mapper.profile.ProfileMapper;
import com.founder.userservice.repository.profile.UserProfileRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.service.profile.ProfileService;
import com.founder.userservice.service.social.SocialGraphService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock private UserProfileRepository userProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProfileMapper profileMapper;
    @Mock private EventMapper eventMapper;
    @Mock private OutboxHelper outboxHelper;
    @Mock private SocialGraphService socialGraphService;

    @InjectMocks private ProfileService profileService;

    private static final Integer USER_ID = 1;
    private static final String PROFILE_PICTURE_URL = "https://cdn.example.com/1/uuid.jpg";

    private User buildUser() {
        return User.builder()
                .id(USER_ID)
                .firstName("Test")
                .lastName("User")
                .email("test@example.com")
                .password("encoded")
                .enabled(true)
                .accountStatus(AccountStatus.ACTIVE)
                .build();
    }

    private UserProfile buildProfile(User user) {
        return UserProfile.builder()
                .id(10)
                .user(user)
                .bio("bio")
                .profilePictureId("old-url")
                .build();
    }

    @Test
    void updateProfilePicture_existingUser_updatesProfilePictureId() {
        var user = buildUser();
        var profile = buildProfile(user);
        var updatedEvent = new ProfileUpdatedEvent(USER_ID, "bio", null, PROFILE_PICTURE_URL, null);

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(USER_ID, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));
        when(userProfileRepository.save(any(UserProfile.class))).thenReturn(profile);
        when(eventMapper.toProfileUpdatedEvent(profile)).thenReturn(updatedEvent);

        profileService.updateProfilePicture(USER_ID, PROFILE_PICTURE_URL);

        assertThat(profile.getProfilePictureId()).isEqualTo(PROFILE_PICTURE_URL);
        verify(userProfileRepository).save(profile);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(USER_ID)), eq("user"),
                eq(EventType.PROFILE_UPDATED), eq(updatedEvent));
    }

    @Test
    void updateProfilePicture_createsProfile_whenNotExists() {
        var user = buildUser();
        var firstSave = UserProfile.builder().user(user).build();
        var savedProfile = UserProfile.builder().id(10).user(user).profilePictureId(PROFILE_PICTURE_URL).build();
        var updatedEvent = new ProfileUpdatedEvent(USER_ID, null, null, PROFILE_PICTURE_URL, null);

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(USER_ID, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        when(userProfileRepository.save(any(UserProfile.class))).thenReturn(firstSave, savedProfile);
        when(eventMapper.toProfileUpdatedEvent(savedProfile)).thenReturn(updatedEvent);

        profileService.updateProfilePicture(USER_ID, PROFILE_PICTURE_URL);

        var captor = ArgumentCaptor.forClass(UserProfile.class);
        verify(userProfileRepository, times(2)).save(captor.capture());
        var saves = captor.getAllValues();
        assertThat(saves.get(0).getUser()).isEqualTo(user);
        assertThat(saves.get(1).getProfilePictureId()).isEqualTo(PROFILE_PICTURE_URL);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(USER_ID)), eq("user"),
                eq(EventType.PROFILE_UPDATED), any());
    }

    @Test
    void updateProfilePicture_userNotFound_throwsUserException() {
        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(99, AccountStatus.ACTIVE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.updateProfilePicture(99, PROFILE_PICTURE_URL))
                .isInstanceOf(UserException.class);

        verify(userProfileRepository, never()).findByUserId(anyInt());
        verify(outboxHelper, never()).saveOutbox(anyString(), anyString(), any(), any());
    }

    @Test
    void updateProfilePicture_publishesProfileUpdatedEvent() {
        var user = buildUser();
        var profile = buildProfile(user);
        var updatedEvent = new ProfileUpdatedEvent(USER_ID, "bio", null, PROFILE_PICTURE_URL, null);

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(USER_ID, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));
        when(userProfileRepository.save(any(UserProfile.class))).thenReturn(profile);
        when(eventMapper.toProfileUpdatedEvent(profile)).thenReturn(updatedEvent);

        profileService.updateProfilePicture(USER_ID, PROFILE_PICTURE_URL);

        verify(eventMapper).toProfileUpdatedEvent(profile);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(USER_ID)), eq("user"),
                eq(EventType.PROFILE_UPDATED), eq(updatedEvent));
    }

    @Test
    void getPublicProfile_blockedRequester_shouldUseRestrictedResponse() {
        var user = buildUser();
        var profile = buildProfile(user);
        var response = ProfileResponse.builder()
                .userId(USER_ID)
                .userName("test")
                .firstName("Test")
                .lastName("User")
                .profilePictureId(PROFILE_PICTURE_URL)
                .build();

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(USER_ID, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserIdAndDeletedFalse(USER_ID)).thenReturn(Optional.of(profile));
        when(socialGraphService.isBlocking(USER_ID, 2)).thenReturn(true);
        when(profileMapper.toRestrictedResponse(profile)).thenReturn(response);

        var result = profileService.getPublicProfile(USER_ID, 2, PageRequest.of(0, 20));

        assertThat(result).isEqualTo(response);
        verify(profileMapper).toRestrictedResponse(profile);
        verify(profileMapper, never()).toResponse(any(UserProfile.class), any());
    }

    @Test
    void getPublicProfile_lockedUser_shouldBeHiddenFromOtherUsers() {
        var user = buildUser();
        user.setAccountLocked(true);
        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(USER_ID, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> profileService.getPublicProfile(USER_ID, 2, PageRequest.of(0, 20)))
                .isInstanceOf(UserException.class)
                .hasMessage(BusinessErrorCodes.USER_NOT_FOUND.getMessage());

        verify(userProfileRepository, never()).findByUserIdAndDeletedFalse(anyInt());
        verifyNoInteractions(socialGraphService, profileMapper);
    }

    @Test
    void getPublicProfile_deletedUser_shouldBeHidden() {
        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(USER_ID, AccountStatus.ACTIVE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.getPublicProfile(USER_ID, 2, PageRequest.of(0, 20)))
                .isInstanceOf(UserException.class)
                .hasMessage(BusinessErrorCodes.USER_NOT_FOUND.getMessage());

        verify(userProfileRepository, never()).findByUserIdAndDeletedFalse(anyInt());
        verifyNoInteractions(socialGraphService, profileMapper);
    }
}
