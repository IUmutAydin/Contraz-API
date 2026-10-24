package com.founder.userservice.entity.user;

import com.founder.userservice.entity.BaseEntity;
import com.founder.userservice.entity.authentication.RefreshToken;
import com.founder.userservice.entity.authentication.Token;
import com.founder.userservice.entity.oauth.OAuthIdentity;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.entity.role.Role;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "users")
public class User extends BaseEntity implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    @Column(unique = true)
    private String userName;

    @Column
    private LocalDate birthDate;

    @Column(nullable = false, length = 254)
    private String email;

    @Column
    private String password;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "user_role",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private List<Role> roles;

    @Column(nullable = false)
    private boolean accountLocked;

    @Column
    private Instant accountLockedUntil;

    @Column(nullable = false)
    private boolean enabled;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "account_status", nullable = false, columnDefinition = "account_status")
    private AccountStatus accountStatus = AccountStatus.PENDING_ACTIVATION;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.LAZY)
    private List<Token> tokens;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private UserProfile profile;

    @OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
    private List<OAuthIdentity> oauthIdentities;

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles.stream()
                .map(role -> new SimpleGrantedAuthority(role.getName()))
                .toList();
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        if (!accountLocked) {
            return true;
        }
        return accountLockedUntil != null && !accountLockedUntil.isAfter(Instant.now());
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled || accountStatus == AccountStatus.DEACTIVATED;
    }

    public boolean isActive() {
        return accountStatus == AccountStatus.ACTIVE;
    }

    public String fullName() {
        return firstName + " " + lastName;
    }

    public String getUserNameField() {
        return userName;
    }
}
