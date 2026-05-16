package com.founder.userservice.service;

import com.founder.userservice.dto.request.ProfileUpdateRequest;
import com.founder.userservice.dto.response.ProfileResponse;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.user.UserProfile;
import com.founder.userservice.exception.error.UserNotFoundException;
import com.founder.userservice.mapper.EventMapper;
import com.founder.userservice.mapper.ProfileMapper;
import com.founder.userservice.repository.user.UserProfileRepository;
import com.founder.userservice.repository.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserProfileRepository userProfileRepository;
    private final UserRepository userRepository;
    private final ProfileMapper profileMapper;
    private final EventMapper eventMapper;
    private final ApplicationEventPublisher eventPublisher;

    public ProfileResponse getProfile(Integer userId) {
        return userProfileRepository.findByUser_Id(userId)
                .map(profileMapper::toResponse)
                .orElseGet(() -> ProfileResponse.builder().userId(userId).build());
    }

    @Transactional
    public ProfileResponse updateProfile(Integer userId, ProfileUpdateRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));

        UserProfile profile = userProfileRepository.findByUser_Id(userId)
                .orElseGet(() -> {
                    UserProfile newProfile = UserProfile.builder().user(user).build();
                    return userProfileRepository.save(newProfile);
                });

        profileMapper.updateFromRequest(request, profile);
        profile = userProfileRepository.save(profile);

        eventPublisher.publishEvent(eventMapper.toProfileUpdatedEvent(profile));
        return profileMapper.toResponse(profile);
    }
}
