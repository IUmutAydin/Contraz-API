package com.founder.userservice.integration.controller.profile;

import com.founder.userservice.config.BaseIT;
import com.founder.userservice.dto.request.profile.ProfileUpdateRequest;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.repository.profile.UserProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProfileControllerIT extends BaseIT {

    @Autowired
    UserProfileRepository userProfileRepository;

    @Test
    void getProfile_existingUser_returns200() throws Exception {
        var user = saveUser();

        mockMvc.perform(get("/user/me/profile")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(user.getId()));
    }

    @Test
    void getProfile_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/user/me/profile"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updateProfile_setsBioAndLocation_returns200() throws Exception {
        var user = saveUser();
        var request = new ProfileUpdateRequest("Hello world", "MIT", "Istanbul");

        mockMvc.perform(put("/user/me/profile")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(user.getId()))
                .andExpect(jsonPath("$.bio").value("Hello world"))
                .andExpect(jsonPath("$.education").value("MIT"))
                .andExpect(jsonPath("$.location").value("Istanbul"));

        var profile = userProfileRepository.findByUserId(user.getId()).orElseThrow();
        assertThat(profile.getBio()).isEqualTo("Hello world");
        assertThat(profile.getLocation()).isEqualTo("Istanbul");
    }

    @Test
    void updateProfile_partialUpdate_onlyBio_returns200() throws Exception {
        var user = saveUser();
        var first = new ProfileUpdateRequest("First bio", null, null);

        mockMvc.perform(put("/user/me/profile")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(first)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("First bio"));

        var second = new ProfileUpdateRequest("Second bio", null, null);

        mockMvc.perform(put("/user/me/profile")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(second)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("Second bio"));
    }

    @Test
    void updateProfile_bioTooLong_returns400() throws Exception {
        var user = saveUser();
        var longBio = "a".repeat(501);
        var request = new ProfileUpdateRequest(longBio, null, null);

        mockMvc.perform(put("/user/me/profile")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateProfile_withoutAuth_returns401() throws Exception {
        var request = new ProfileUpdateRequest("bio", null, null);

        mockMvc.perform(put("/user/me/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }

    // --- GET /api/v1/users/{id}/profile (UserProfileController) ---

    @Test
    void getPublicProfile_existingUserWithProfile_returns200() throws Exception {
        var user = saveUser();
        var profile = UserProfile.builder()
                .user(user)
                .bio("Hello world")
                .education("MIT")
                .location("Istanbul")
                .profilePictureId("pic-123")
                .build();
        userProfileRepository.save(profile);

        mockMvc.perform(get("/users/{id}/profile", user.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(user.getId()))
                .andExpect(jsonPath("$.userName").value("test"))
                .andExpect(jsonPath("$.firstName").value("Test"))
                .andExpect(jsonPath("$.lastName").value("User"))
                .andExpect(jsonPath("$.bio").value("Hello world"))
                .andExpect(jsonPath("$.education").value("MIT"))
                .andExpect(jsonPath("$.location").value("Istanbul"))
                .andExpect(jsonPath("$.profilePictureId").value("pic-123"))
                .andExpect(jsonPath("$.followers.content").isEmpty())
                .andExpect(jsonPath("$.following.content").isEmpty())
                .andExpect(jsonPath("$.relationship.self").value(true))
                .andExpect(jsonPath("$.relationship.following").value(false))
                .andExpect(jsonPath("$.relationship.followedBy").value(false))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void getPublicProfile_reportsRequesterRelationship() throws Exception {
        var requester = saveUser();
        var target = saveUser("target@example.com", "Target", "User");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/users/{id}/follow", target.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/users/{id}/follow", requester.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", target.getId().toString())
                        .header("X-User-Email", target.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/users/{id}/profile", target.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.relationship.self").value(false))
                .andExpect(jsonPath("$.relationship.following").value(true))
                .andExpect(jsonPath("$.relationship.followedBy").value(true))
                .andExpect(jsonPath("$.relationship.blocking").value(false))
                .andExpect(jsonPath("$.relationship.blockedBy").value(false))
                .andExpect(jsonPath("$.followers.content[0].userId").value(requester.getId()))
                .andExpect(jsonPath("$.following.content[0].userId").value(requester.getId()));
    }

    @Test
    void follow_self_returns400WithBusinessError() throws Exception {
        var user = saveUser();

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/users/{id}/follow", user.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(320));
    }

    @Test
    void block_target_removesFollowAndReportsBlockingRelationship() throws Exception {
        var requester = saveUser();
        var target = saveUser("target@example.com", "Target", "User");
        var auth = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/users/{id}/follow", target.getId())
                .header("X-Gateway-Secret", "test-gateway-secret")
                .header("X-User-Id", requester.getId().toString())
                .header("X-User-Email", requester.getEmail())
                .header("X-User-Roles", "USER");
        mockMvc.perform(auth).andExpect(status().isNoContent());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/users/{id}/block", target.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/users/{id}/profile", target.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.relationship.following").value(false))
                .andExpect(jsonPath("$.relationship.blocking").value(true));
    }

    @Test
    void getPublicProfile_blockedRequester_shouldKeepNameAndProfilePictureOnly() throws Exception {
        var blocker = saveUser("blocker@example.com", "Blocker", "User");
        var blocked = saveUser("blocked@example.com", "Blocked", "User");
        userProfileRepository.save(UserProfile.builder()
                .user(blocker)
                .bio("private bio")
                .education("private education")
                .location("private location")
                .profilePictureId("private-picture")
                .build());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/users/{id}/block", blocked.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", blocker.getId().toString())
                        .header("X-User-Email", blocker.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/users/{id}/profile", blocker.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", blocked.getId().toString())
                        .header("X-User-Email", blocked.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(blocker.getId()))
                .andExpect(jsonPath("$.userName").value("blocker"))
                .andExpect(jsonPath("$.firstName").value("Blocker"))
                .andExpect(jsonPath("$.lastName").value("User"))
                .andExpect(jsonPath("$.bio").isEmpty())
                .andExpect(jsonPath("$.education").isEmpty())
                .andExpect(jsonPath("$.location").isEmpty())
                .andExpect(jsonPath("$.profilePictureId").value("private-picture"))
                .andExpect(jsonPath("$.followers").doesNotExist())
                .andExpect(jsonPath("$.following").doesNotExist());
    }

    @Test
    void socialLists_returnFollowingFollowersAndBlockedUsers() throws Exception {
        var requester = saveUser();
        var following = saveUser("following@example.com", "Following", "User");
        var follower = saveUser("follower@example.com", "Follower", "User");
        var blocked = saveUser("blocked@example.com", "Blocked", "User");
        var auth = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/users/{id}/follow", following.getId())
                .header("X-Gateway-Secret", "test-gateway-secret")
                .header("X-User-Id", requester.getId().toString())
                .header("X-User-Email", requester.getEmail())
                .header("X-User-Roles", "USER");
        mockMvc.perform(auth).andExpect(status().isNoContent());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/users/{id}/follow", requester.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", follower.getId().toString())
                        .header("X-User-Email", follower.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/users/{id}/block", blocked.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/user/me/following")
                        .param("sort", "invalid")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].userId").value(following.getId()));

        mockMvc.perform(get("/user/me/followers")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].userId").value(follower.getId()));

        mockMvc.perform(get("/user/me/blocked")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].userId").value(blocked.getId()));
    }

    @Test
    void removeFollower_removesIncomingFollow() throws Exception {
        var requester = saveUser();
        var follower = saveUser("follower@example.com", "Follower", "User");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/users/{id}/follow", requester.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", follower.getId().toString())
                        .header("X-User-Email", follower.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/users/{id}/followers", follower.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/user/me/followers")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void getPublicProfile_nonExistentUser_returns404() throws Exception {
        mockMvc.perform(get("/users/{id}/profile", 9999)
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.businessErrorCode").value(310))
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void getPublicProfile_lockedUser_returnsUserNotFound() throws Exception {
        var requester = saveUser("requester@example.com", "Requesting", "User");
        var locked = saveUser("locked@example.com", "Locked", "User");
        locked.setAccountLocked(true);
        userRepository.save(locked);

        mockMvc.perform(get("/users/{id}/profile", locked.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.businessErrorCode").value(310))
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("User not found"));
    }

    @Test
    void getPublicProfile_deactivatedUser_returnsUserNotFound() throws Exception {
        var requester = saveUser("requester@example.com", "Requesting", "User");
        var deactivated = saveUser("deactivated@example.com", "Deactivated", "User");
        deactivated.setAccountStatus(AccountStatus.DEACTIVATED);
        userRepository.save(deactivated);

        mockMvc.perform(get("/users/{id}/profile", deactivated.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.businessErrorCode").value(310))
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("User not found"));
    }

    @Test
    void getPublicProfile_userWithoutProfile_returns200() throws Exception {
        var user = saveUser("noprofile@test.com", "No", "Profile");

        mockMvc.perform(get("/users/{id}/profile", user.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(user.getId()))
                .andExpect(jsonPath("$.userName").value("noprofile"))
                .andExpect(jsonPath("$.firstName").value("No"))
                .andExpect(jsonPath("$.lastName").value("Profile"))
                .andExpect(jsonPath("$.bio").isEmpty())
                .andExpect(jsonPath("$.education").isEmpty())
                .andExpect(jsonPath("$.location").isEmpty())
                .andExpect(jsonPath("$.profilePictureId").isEmpty())
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void getPublicProfile_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/users/{id}/profile", 1))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void searchUsers_matchingActiveUsers_returnsPublicFields() throws Exception {
        var requester = saveUser();
        var matched = saveUser("john.doe@example.com", "John", "Doe");
        userProfileRepository.save(UserProfile.builder()
                .user(matched)
                .profilePictureId("pic-42")
                .build());

        mockMvc.perform(get("/users/search")
                        .param("query", "JOHN")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].userId").value(matched.getId()))
                .andExpect(jsonPath("$.content[0].userName").value("john.doe"))
                .andExpect(jsonPath("$.content[0].firstName").value("John"))
                .andExpect(jsonPath("$.content[0].lastName").value("Doe"))
                .andExpect(jsonPath("$.content[0].profilePictureId").value("pic-42"))
                .andExpect(jsonPath("$.content[0].email").doesNotExist());
    }

    @Test
    void searchUsers_disabledLockedAndDeletedUsers_excludesThem() throws Exception {
        var requester = saveUser();
        var disabled = saveUser("disabled@example.com", "Hidden", "Disabled");
        disabled.setEnabled(false);
        userRepository.save(disabled);
        var locked = saveUser("locked@example.com", "Hidden", "Locked");
        locked.setAccountLocked(true);
        userRepository.save(locked);
        var deactivated = saveUser("deactivated@example.com", "Hidden", "Deactivated");
        deactivated.setAccountStatus(AccountStatus.DEACTIVATED);
        userRepository.save(deactivated);

        mockMvc.perform(get("/users/search")
                        .param("query", "Hidden")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void searchUsers_shortQuery_returns400() throws Exception {
        var requester = saveUser();

        mockMvc.perform(get("/users/search")
                        .param("query", "a")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", requester.getId().toString())
                        .header("X-User-Email", requester.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.validationErrors").isMap());
    }

    @Test
    void searchUsers_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/users/search").param("query", "john"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getProfile_shouldNotExposeEmail() throws Exception {
        var user = saveUser();
        var profile = UserProfile.builder()
                .user(user)
                .bio("Hello")
                .build();
        userProfileRepository.save(profile);

        mockMvc.perform(get("/user/me/profile")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").doesNotExist());
    }
}
