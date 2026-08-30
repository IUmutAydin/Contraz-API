package com.founder.userservice.entity.profile;

import com.founder.userservice.entity.BaseEntity;
import com.founder.userservice.entity.user.User;
import jakarta.persistence.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "user_profiles")
public class UserProfile extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column
    private String bio;

    @Column
    private String education;

    @Column
    private String profilePictureId;

    @Column
    private String location;
}
