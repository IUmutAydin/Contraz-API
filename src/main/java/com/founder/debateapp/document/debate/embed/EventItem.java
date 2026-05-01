package com.founder.debateapp.document.debate.embed;

import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventItem {

    private Integer participantId;
    private UserEmbed user;
    private String event;
    private String reason;
    private Instant timestamp;
}
