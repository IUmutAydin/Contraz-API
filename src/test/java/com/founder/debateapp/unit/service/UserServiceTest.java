package com.founder.debateapp.unit.service;

import com.founder.debateapp.dto.request.user.UserPatchRequest;
import com.founder.debateapp.dto.request.user.UserProfileUpdateRequest;
import com.founder.debateapp.dto.request.user.UserUpdateRequest;
import com.founder.debateapp.dto.response.user.UserProfileResponse;
import com.founder.debateapp.dto.response.user.UserResponse;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.entity.user.UserProfile;
import com.founder.debateapp.exception.error.user.IncorrectPasswordException;
import com.founder.debateapp.exception.error.user.UserNotFoundException;
import com.founder.debateapp.fixture.UserFixture;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.mapper.UserMapper;
import com.founder.debateapp.repository.user.UserProfileRepository;
import com.founder.debateapp.repository.user.UserRepository;
import com.founder.debateapp.service.core.user.UserService;
import com.founder.debateapp.service.sync.event.ProfileUpdatedEvent;
import com.founder.debateapp.service.sync.event.UserDeletedEvent;
import com.founder.debateapp.service.sync.event.UserSoftDeletedEvent;
import com.founder.debateapp.service.sync.event.UserUpdatedEvent;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserMapper userMapper;

    @Mock
    private EventMapper eventMapper;

    @Mock
    private OutboxHelper outboxHelper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void findById_found_shouldReturn() {
        var user = UserFixture.withId(1);
        when(userRepository.findById(1)).thenReturn(Optional.of(user));

        var result = userService.findById(1);

        assertThat(result).isEqualTo(user);
    }

    @Test
    void findById_notFound_shouldThrow() {
        when(userRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.findById(99))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessage("User not found");
    }

    @Test
    void findByEmail_found() {
        var user = UserFixture.withIdAndEmail(1, "test@example.com");
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));

        var result = userService.findByEmail("test@example.com");

        assertThat(result).isEqualTo(user);
    }

    @Test
    void findByEmail_notFound_shouldReturnNull() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        var result = userService.findByEmail("missing@example.com");

        assertThat(result).isNull();
    }

    @Test
    void getUser_shouldReturnResponse() {
        var user = UserFixture.withId(1);
        var response = new UserResponse("Test", "User", "testuser", "test@example.com",
                LocalDate.of(2000, 1, 1), true, null);
        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(userMapper.toResponse(user)).thenReturn(response);

        var result = userService.getUser(1);

        assertThat(result).isEqualTo(response);
    }

    @Test
    void updateUser_shouldUpdateAndPublish() {
        var user = UserFixture.withId(1);
        var request = new UserUpdateRequest("NewFirst", "NewLast", "newuser", LocalDate.of(1995, 5, 15));
        var response = new UserResponse("NewFirst", "NewLast", "newuser", "test@example.com",
                LocalDate.of(1995, 5, 15), true, null);
        var event = new UserUpdatedEvent(1, "NewFirst", "NewLast", "newuser", "test@example.com",
                LocalDate.of(1995, 5, 15), true);

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toResponse(user)).thenReturn(response);
        when(eventMapper.toUserUpdatedEvent(user)).thenReturn(event);

        var result = userService.updateUser(1, request);

        assertThat(result).isEqualTo(response);
        verify(userMapper).updateFromRequest(request, user);
        verify(outboxHelper).publishAndSave(AggregateType.USER, 1, EventType.USER_UPDATED, event);
    }

    @Test
    void patchUser_shouldPatchAndPublish() {
        var user = UserFixture.withId(1);
        var request = new UserPatchRequest("PatchedFirst", null, null, null);
        var response = new UserResponse("PatchedFirst", "User", "testuser", "test@example.com",
                LocalDate.of(2000, 1, 1), true, null);
        var event = new UserUpdatedEvent(1, "PatchedFirst", "User", "testuser", "test@example.com",
                LocalDate.of(2000, 1, 1), true);

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toResponse(user)).thenReturn(response);
        when(eventMapper.toUserUpdatedEvent(user)).thenReturn(event);

        var result = userService.patchUser(1, request);

        assertThat(result).isEqualTo(response);
        verify(userMapper).patchFromRequest(request, user);
        verify(outboxHelper).publishAndSave(AggregateType.USER, 1, EventType.USER_UPDATED, event);
    }

    @Test
    void delete_shouldSoftDelete() {
        var user = UserFixture.withId(1);
        var event = new UserSoftDeletedEvent(1);

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(eventMapper.toUserSoftDeletedEvent(user)).thenReturn(event);

        userService.delete(1);

        assertThat(user.isDeleted()).isTrue();
        verify(userRepository).save(user);
        verify(outboxHelper).publishAndSave(AggregateType.USER, 1, EventType.USER_SOFT_DELETED, event);
    }

    @Test
    void deletePermanently_correctPassword_shouldDelete() {
        var user = UserFixture.withId(1);
        var event = new UserDeletedEvent(1);

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correctPass", user.getPassword())).thenReturn(true);
        when(eventMapper.toUserDeletedEvent(user)).thenReturn(event);

        userService.deletePermanently(1, "correctPass");

        verify(userRepository).delete(user);
        verify(outboxHelper).publishAndSave(AggregateType.USER, 1, EventType.USER_DELETED, event);
    }

    @Test
    void deletePermanently_wrongPassword_shouldThrow() {
        var user = UserFixture.withId(1);
        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongPass", user.getPassword())).thenReturn(false);

        assertThatThrownBy(() -> userService.deletePermanently(1, "wrongPass"))
                .isInstanceOf(IncorrectPasswordException.class)
                .hasMessage("Password is incorrect");

        verify(userRepository, never()).delete(any());
        verify(outboxHelper, never()).publishAndSave(any(), any(Integer.class), any(), any());
    }

    @Test
    void getProfile_existingProfile_shouldReturn() {
        var user = UserFixture.withId(1);
        var profile = UserProfile.builder().id(10).user(user).bio("Hello").build();
        var response = new UserProfileResponse(10, 1, "Hello", null, null, null);

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(1)).thenReturn(Optional.of(profile));
        when(userMapper.toProfileResponse(profile)).thenReturn(response);

        var result = userService.getProfile(1);

        assertThat(result).isEqualTo(response);
    }

    @Test
    void getProfile_noProfile_shouldCreate() {
        var user = UserFixture.withId(1);
        var response = new UserProfileResponse(1, 1, null, null, null, null);

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(1)).thenReturn(Optional.empty());
        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userMapper.toProfileResponse(any(UserProfile.class))).thenReturn(response);

        var result = userService.getProfile(1);

        assertThat(result).isEqualTo(response);
        verify(userProfileRepository).save(argThat(p -> p.getUser().equals(user)));
    }

    @Test
    void updateProfile_shouldUpdateAndPublish() {
        var user = UserFixture.withId(1);
        var profile = UserProfile.builder().id(10).user(user).build();
        var request = new UserProfileUpdateRequest("New bio", "MIT", "http://pic.png", "Istanbul");
        var response = new UserProfileResponse(10, 1, "New bio", "MIT", "http://pic.png", "Istanbul");
        var event = new ProfileUpdatedEvent(1, "New bio", "MIT", "http://pic.png", "Istanbul");

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(1)).thenReturn(Optional.of(profile));
        when(userProfileRepository.save(profile)).thenReturn(profile);
        when(userMapper.toProfileResponse(profile)).thenReturn(response);
        when(eventMapper.toProfileUpdatedEvent(profile)).thenReturn(event);

        var result = userService.updateProfile(1, request);

        assertThat(result).isEqualTo(response);
        verify(userMapper).updateProfileFromRequest(request, profile);
        verify(outboxHelper).publishAndSave(AggregateType.PROFILE, 1, EventType.PROFILE_UPDATED, event);
    }
}
