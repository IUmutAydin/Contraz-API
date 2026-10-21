package com.founder.debateservice.document.redis;

import com.redis.om.spring.annotations.Document;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(timeToLive = 43200)
public class CachedUserProfileDocument {

    @Id
    private Integer userId;

    private String username;

    private String firstName;

    private String lastName;

    private String profilePictureId;

    private boolean profileLoadedFromMongo;
}
