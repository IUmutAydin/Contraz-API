package com.founder.userservice.mapper.club;

import com.founder.userservice.dto.response.club.ClubMembershipContextResponse;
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
    @Mapping(source = "user.userNameField", target = "userName")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    @Mapping(source = "user.profile.profilePictureId", target = "profilePictureId")
    ClubMembershipResponse toResponse(ClubMembership membership);

    ClubMembershipContextResponse toContextResponse(ClubMembership membership);
}
