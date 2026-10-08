package com.founder.debateservice.document.user;

import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "user_profiles")
public class UserProfileDocument {

    @org.springframework.data.annotation.Id
    private String id;

    @Indexed(unique = true)
    private Integer userId;

    private String firstName;
    private String lastName;
    private String userName;
    private String email;
    private Boolean enabled;
    private String bio;
    private String education;
    private String profilePictureId;
    private String location;

    @Builder.Default
    private String accountStatus = "ACTIVE";

    @Builder.Default
    private List<String> interestedTags = new ArrayList<>();

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
