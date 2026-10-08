package com.founder.debateservice.entity.debate;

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
public class MvpVoteResult {

    private Integer userId;

    private String userName;

    private String profilePictureId;

    private Integer voteCount;
}
