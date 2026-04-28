package com.founder.debateapp.document.debate.embed;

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
    private String mediaUrl;
    private Integer sequenceOrder;
    private String turnPosition;
    private Instant createdAt;
    private Instant updatedAt;
}
