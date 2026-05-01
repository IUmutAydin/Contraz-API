package com.founder.debateapp.fixture;

import com.founder.debateapp.entity.role.Role;
import com.founder.debateapp.entity.user.User;
import java.time.LocalDate;
import java.util.List;

public class UserFixture {

    public static User.UserBuilder builder() {
        return User.builder()
                .firstName("Test")
                .lastName("User")
                .userName("testuser")
                .email("test@example.com")
                .password("encodedPassword")
                .birthDate(LocalDate.of(2000, 1, 1))
                .accountLocked(false)
                .enabled(true)
                .roles(List.of());
    }

    public static User defaultUser() {
        return builder().build();
    }

    public static User withId(Integer id) {
        return builder().id(id).build();
    }

    public static User withIdAndEmail(Integer id, String email) {
        return builder().id(id).email(email).build();
    }

    public static User creator() {
        return builder().id(1).firstName("Creator").userName("creator").email("creator@example.com").build();
    }

    public static User participant() {
        return builder().id(2).firstName("Participant").userName("participant").email("participant@example.com").build();
    }

    public static User observer() {
        return builder().id(3).firstName("Observer").userName("observer").email("observer@example.com").build();
    }

    public static User stranger() {
        return builder().id(4).firstName("Stranger").userName("stranger").email("stranger@example.com").build();
    }
}
