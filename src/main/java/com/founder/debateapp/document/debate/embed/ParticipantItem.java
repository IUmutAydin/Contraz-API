package com.founder.debateapp.document.debate.embed;

import lombok.*;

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
}
