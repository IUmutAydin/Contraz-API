package com.founder.debateservice.unit.mapper.vote;

import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.mapper.vote.MvpVoteMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;

class MvpVoteMapperTest {

    private final MvpVoteMapper mapper = Mappers.getMapper(MvpVoteMapper.class);

    @Test
    void toResult_withProfile_shouldMapCandidateAndProfileFields() {
        var profile = CachedUserProfileDocument.builder()
                .userId(20)
                .username("jane")
                .profilePictureId("picture-20")
                .build();

        var result = mapper.toResult(20, 7L, profile);

        assertThat(result.getUserId()).isEqualTo(20);
        assertThat(result.getUserName()).isEqualTo("jane");
        assertThat(result.getProfilePictureId()).isEqualTo("picture-20");
        assertThat(result.getVoteCount()).isEqualTo(7);
    }

    @Test
    void toResult_withoutProfile_shouldKeepProfileFieldsNull() {
        var result = mapper.toResult(20, 2L, null);

        assertThat(result.getUserId()).isEqualTo(20);
        assertThat(result.getUserName()).isNull();
        assertThat(result.getProfilePictureId()).isNull();
        assertThat(result.getVoteCount()).isEqualTo(2);
    }
}
