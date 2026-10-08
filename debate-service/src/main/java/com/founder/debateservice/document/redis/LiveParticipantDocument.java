package com.founder.debateservice.document.redis;

import com.redis.om.spring.annotations.Document;
import com.redis.om.spring.annotations.Indexed;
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
public class LiveParticipantDocument {

    @Id
    private String id;

    @Indexed
    private Integer debateId;

    @Indexed
    private Integer userId;

    @Indexed
    private String side;

    @Indexed
    private String role;

    @Indexed
    private String status;
}
