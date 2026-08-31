package com.founder.debateapp.mapper.vote;

import com.founder.debateapp.document.redis.CachedUserProfileDocument;
import com.founder.debateapp.entity.debate.MvpVoteResult;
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
