package com.founder.debateapp.service.user;

import com.founder.debateapp.dto.request.user.UserPatchRequest;
import com.founder.debateapp.dto.request.user.UserUpdateRequest;
import com.founder.debateapp.dto.response.user.UserResponse;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.mapper.UserMapper;
import com.founder.debateapp.repository.user.UserRepository;
import com.founder.debateapp.exception.error.UserNotFoundException;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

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

    public UserResponse getProfile(Integer userId) {
        return userMapper.toResponse(findById(userId));
    }

    @Transactional
    public UserResponse updateProfile(Integer userId, UserUpdateRequest request) {
        var user = findById(userId);
        userMapper.updateFromRequest(request, user);
        userRepository.save(user);
        return userMapper.toResponse(user);
    }

    @Transactional
    public UserResponse patchProfile(Integer userId, UserPatchRequest request) {
        var user = findById(userId);
        userMapper.patchFromRequest(request, user);
        userRepository.save(user);
        return userMapper.toResponse(user);
    }

    @Transactional
    public void delete(Integer id) {
        var user = findById(id);
        user.setDeleted(true);
        userRepository.save(user);
    }

    @Transactional
    public void deletePermanently(Integer id) {
        var user = findById(id);
        user.setDeleted(true);
        userRepository.save(user);
    }
}
