package com.founder.debateservice.document.debate.embed;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionEmbed {

    private Integer debateId;
    private String format;
    private String status;
}
