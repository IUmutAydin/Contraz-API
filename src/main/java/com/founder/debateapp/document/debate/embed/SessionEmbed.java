package com.founder.debateapp.document.debate.embed;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionEmbed {

    private Integer debateId;
    private String topic;
    private String format;
    private String status;
}
