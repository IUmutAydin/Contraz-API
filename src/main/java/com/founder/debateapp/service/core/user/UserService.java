package com.founder.debateapp.service.core.user;

import com.founder.debateapp.dto.request.user.UserProfilePatchRequest;
import com.founder.debateapp.dto.request.user.UserProfileUpdateRequest;
import com.founder.debateapp.dto.request.user.UserPatchRequest;
import com.founder.debateapp.dto.request.user.UserUpdateRequest;
import com.founder.debateapp.dto.response.user.UserProfileResponse;
import com.founder.debateapp.dto.response.user.UserResponse;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.entity.user.UserProfile;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.mapper.UserMapper;
import com.founder.debateapp.repository.user.UserProfileRepository;
import com.founder.debateapp.repository.user.UserRepository;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.exception.error.user.IncorrectPasswordException;
import com.founder.debateapp.exception.error.user.UserNotFoundException;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserMapper userMapper;
    private final EventMapper eventMapper;
    private final OutboxHelper outboxHelper;
    private final PasswordEncoder passwordEncoder;

    public void save(User user) {
        userRepository.save(user);
    }

    public User findById(Integer id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
    }

    public User findByEmail(String email) {
        return userRepository.findByEmail(email).orElse(null);
    }

    public UserResponse getUser(Integer userId) {
        return userMapper.toResponse(findById(userId));
    }

    @Transactional
    public UserResponse updateUser(Integer userId, UserUpdateRequest request) {
        var user = findById(userId);
        userMapper.updateFromRequest(request, user);
        userRepository.save(user);

        outboxHelper.publishAndSave(AggregateType.USER, user.getId(), EventType.USER_UPDATED,
                eventMapper.toUserUpdatedEvent(user));

        return userMapper.toResponse(user);
    }

    @Transactional
    public UserResponse patchUser(Integer userId, UserPatchRequest request) {
        var user = findById(userId);
        userMapper.patchFromRequest(request, user);
        userRepository.save(user);

        outboxHelper.publishAndSave(AggregateType.USER, user.getId(), EventType.USER_UPDATED,
                eventMapper.toUserUpdatedEvent(user));

        return userMapper.toResponse(user);
    }

    @Transactional
    public void delete(Integer id) {
        var user = findById(id);
        user.setDeleted(true);
        userRepository.save(user);

        outboxHelper.publishAndSave(AggregateType.USER, user.getId(), EventType.USER_SOFT_DELETED,
                eventMapper.toUserSoftDeletedEvent(user));
    }

    @Transactional
    public void deletePermanently(Integer id, String password) {
        var user = findById(id);
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new IncorrectPasswordException("Password is incorrect");
        }
        userRepository.delete(user);

        outboxHelper.publishAndSave(AggregateType.USER, user.getId(), EventType.USER_DELETED,
                eventMapper.toUserDeletedEvent(user));
    }

    public UserProfileResponse getProfile(Integer userId) {
        findById(userId);
        return userMapper.toProfileResponse(findOrCreateProfile(userId));
    }

    @Transactional
    public UserProfileResponse updateProfile(Integer userId, UserProfileUpdateRequest request) {
        findById(userId);
        var profile = findOrCreateProfile(userId);
        userMapper.updateProfileFromRequest(request, profile);
        userProfileRepository.save(profile);

        outboxHelper.publishAndSave(AggregateType.PROFILE, userId, EventType.PROFILE_UPDATED,
                eventMapper.toProfileUpdatedEvent(profile));

        return userMapper.toProfileResponse(profile);
    }

    @Transactional
    public UserProfileResponse patchProfile(Integer userId, UserProfilePatchRequest request) {
        findById(userId);
        var profile = findOrCreateProfile(userId);
        userMapper.patchProfileFromRequest(request, profile);
        userProfileRepository.save(profile);

        outboxHelper.publishAndSave(AggregateType.PROFILE, userId, EventType.PROFILE_UPDATED,
                eventMapper.toProfileUpdatedEvent(profile));

        return userMapper.toProfileResponse(profile);
    }

    private UserProfile findOrCreateProfile(Integer userId) {
        return userProfileRepository.findByUserId(userId)
                .orElseGet(() -> {
                    var user = findById(userId);
                    var profile = UserProfile.builder().user(user).build();
                    return userProfileRepository.save(profile);
                });
    }
}
