package com.founder.debateservice.document.debate.embed;

import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArgumentItem {

    private String argumentId;
    private Integer participantId;
    private UserEmbed user;
    private String side;
    private String content;
    private Instant createdAt;
    private Instant updatedAt;
    private boolean deleted;
}
