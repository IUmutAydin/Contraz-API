package com.founder.userservice.unit.mapper.user;

import com.founder.userservice.dto.request.authentication.RegistrationRequest;
import com.founder.userservice.dto.request.user.UserPatchRequest;
import com.founder.userservice.dto.request.user.UserUpdateRequest;
import com.founder.userservice.dto.response.user.UserResponse;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.mapper.user.UserMapper;
import com.founder.userservice.mapper.user.UserMapperImpl;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class UserMapperTest {

    private final UserMapper mapper = new UserMapperImpl();

    @Test
    void toUser_shouldMapRegistrationRequest() {
        var request = new RegistrationRequest("John", "Doe", "johndoe", LocalDate.of(1995, 5, 15), "john@example.com", "Password123!");

        var user = mapper.toUser(request);

        assertThat(user.getFirstName()).isEqualTo("John");
        assertThat(user.getLastName()).isEqualTo("Doe");
        assertThat(user.getUserNameField()).isEqualTo("johndoe");
        assertThat(user.getBirthDate()).isEqualTo(LocalDate.of(1995, 5, 15));
        assertThat(user.getEmail()).isEqualTo("john@example.com");
        assertThat(user.getPassword()).isEqualTo("Password123!");
    }

    @Test
    void toResponse_shouldMapUser() {
        var user = User.builder()
                .id(1)
                .firstName("John")
                .lastName("Doe")
                .email("john@example.com")
                .userName("johndoe")
                .enabled(true)
                .birthDate(LocalDate.of(1995, 1, 1))
                .build();

        var response = mapper.toResponse(user);

        assertThat(response.id()).isEqualTo(1);
        assertThat(response.firstName()).isEqualTo("John");
        assertThat(response.lastName()).isEqualTo("Doe");
        assertThat(response.email()).isEqualTo("john@example.com");
        assertThat(response.userName()).isEqualTo("johndoe");
        assertThat(response.enabled()).isTrue();
        assertThat(response.birthDate()).isEqualTo(LocalDate.of(1995, 1, 1));
    }

    @Test
    void toSearchResponse_shouldMapPublicFieldsAndProfilePicture() {
        var user = User.builder()
                .id(42)
                .firstName("John")
                .lastName("Doe")
                .userName("johndoe")
                .email("john@example.com")
                .build();
        user.setProfile(UserProfile.builder()
                .user(user)
                .profilePictureId("pic-42")
                .build());

        var response = mapper.toSearchResponse(user);

        assertThat(response.userId()).isEqualTo(42);
        assertThat(response.userName()).isEqualTo("johndoe");
        assertThat(response.firstName()).isEqualTo("John");
        assertThat(response.lastName()).isEqualTo("Doe");
        assertThat(response.profilePictureId()).isEqualTo("pic-42");
    }

    @Test
    void updateFromRequest_shouldUpdateNonNullFields() {
        var user = User.builder()
                .id(1)
                .firstName("Old")
                .lastName("Name")
                .email("old@example.com")
                .userName("olduser")
                .build();
        var request = new UserUpdateRequest("New", "Name", "newuser", null, null);

        mapper.updateFromRequest(request, user);

        assertThat(user.getFirstName()).isEqualTo("New");
        assertThat(user.getLastName()).isEqualTo("Name");
        assertThat(user.getUserNameField()).isEqualTo("newuser");
        assertThat(user.getEmail()).isEqualTo("old@example.com");
    }

    @Test
    void patchFromRequest_shouldIgnoreNullFields() {
        var user = User.builder()
                .id(1)
                .firstName("Old")
                .lastName("Name")
                .userName("olduser")
                .birthDate(LocalDate.of(2000, 1, 1))
                .build();
        var request = new UserPatchRequest("Patched", null, null, null);

        mapper.patchFromRequest(request, user);

        assertThat(user.getFirstName()).isEqualTo("Patched");
        assertThat(user.getLastName()).isEqualTo("Name");
        assertThat(user.getUserNameField()).isEqualTo("olduser");
        assertThat(user.getBirthDate()).isEqualTo(LocalDate.of(2000, 1, 1));
    }
}
