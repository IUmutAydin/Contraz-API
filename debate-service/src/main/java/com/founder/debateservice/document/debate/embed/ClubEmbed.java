package com.founder.debateservice.document.debate.embed;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClubEmbed {

    private Integer clubId;
    private String title;
    private String bannerRef;
}
