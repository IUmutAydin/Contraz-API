package com.founder.userservice.mapper.club;

import com.founder.userservice.dto.response.club.ClubResponse;
import com.founder.userservice.entity.club.Club;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ClubMapper {

    ClubResponse toResponse(Club club);

    @Mapping(source = "memberCount", target = "memberCount")
    ClubResponse toResponse(Club club, long memberCount);
}
