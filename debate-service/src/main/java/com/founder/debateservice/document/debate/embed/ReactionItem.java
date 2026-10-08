package com.founder.debateservice.document.debate.embed;

import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReactionItem {

    private String argumentId;
    private UserEmbed user;
    private String type;
    private Instant createdAt;
}
