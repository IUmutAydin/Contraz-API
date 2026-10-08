package com.founder.debateservice.document.debate.embed;

import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ParticipantItem {

    private Integer participantId;
    private UserEmbed user;
    private String side;
    private String role;
    private String status;
    private Instant createdAt;
}
