package com.founder.userservice.mapper.club;

import com.founder.userservice.dto.response.club.ClubMembershipResponse;
import com.founder.userservice.entity.club.ClubMembership;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ClubMembershipMapper {

    @Mapping(source = "id", target = "membershipId")
    @Mapping(source = "club.id", target = "clubId")
    @Mapping(source = "user.id", target = "userId")
    ClubMembershipResponse toResponse(ClubMembership membership);
}
