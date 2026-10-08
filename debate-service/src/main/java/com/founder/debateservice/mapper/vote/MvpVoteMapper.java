package com.founder.debateservice.mapper.vote;

import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.entity.debate.MvpVoteResult;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface MvpVoteMapper {
    @Mapping(source = "candidateId", target = "userId")
    @Mapping(source = "voteCount", target = "voteCount")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    MvpVoteResult toResult(Integer candidateId, long voteCount, CachedUserProfileDocument profile);
}
