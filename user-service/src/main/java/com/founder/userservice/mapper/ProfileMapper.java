package com.founder.userservice.mapper;

import com.founder.userservice.dto.request.ProfileUpdateRequest;
import com.founder.userservice.dto.response.ProfileResponse;
import com.founder.userservice.dto.response.ProfileRelationshipResponse;
import com.founder.userservice.entity.user.UserProfile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
        unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ProfileMapper {

    @Mapping(source = "user.id", target = "userId")
    @Mapping(source = "user.userNameField", target = "userName")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    ProfileResponse toResponse(UserProfile profile);

    @Mapping(source = "profile.user.id", target = "userId")
    @Mapping(source = "profile.user.userNameField", target = "userName")
    @Mapping(source = "profile.user.firstName", target = "firstName")
    @Mapping(source = "profile.user.lastName", target = "lastName")
    @Mapping(source = "relationship", target = "relationship")
    ProfileResponse toResponse(UserProfile profile, ProfileRelationshipResponse relationship);

    @Mapping(target = "bio", ignore = true)
    @Mapping(target = "education", ignore = true)
    @Mapping(target = "location", ignore = true)
    @Mapping(target = "relationship", ignore = true)
    @Mapping(source = "user.id", target = "userId")
    @Mapping(source = "user.userNameField", target = "userName")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    ProfileResponse toRestrictedResponse(UserProfile profile);

    void updateFromRequest(ProfileUpdateRequest request, @MappingTarget UserProfile profile);
}
