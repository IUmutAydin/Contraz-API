package com.founder.debateservice.document.debate.embed;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserEmbed {

    private Integer userId;
    private String firstName;
    private String lastName;
    private String userName;
    private String profilePictureId;
}
