package com.founder.userservice.repository.profile;

import com.founder.userservice.entity.profile.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserProfileRepository extends JpaRepository<UserProfile, Integer> {

    Optional<UserProfile> findByUserId(Integer userId);

    Optional<UserProfile> findByUserIdAndDeletedFalse(Integer userId);
}
