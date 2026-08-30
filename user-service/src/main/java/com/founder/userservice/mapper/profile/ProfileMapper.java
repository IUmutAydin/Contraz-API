package com.founder.userservice.mapper.profile;

import com.founder.userservice.dto.request.profile.ProfileUpdateRequest;
import com.founder.userservice.dto.response.profile.ProfileResponse;
import com.founder.userservice.dto.response.profile.ProfileRelationshipResponse;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import com.founder.userservice.entity.profile.UserProfile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import org.springframework.data.domain.Page;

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
    @Mapping(target = "followers", ignore = true)
    @Mapping(target = "following", ignore = true)
    @Mapping(source = "relationship", target = "relationship")
    ProfileResponse toResponse(UserProfile profile, ProfileRelationshipResponse relationship);

    @Mapping(source = "profile.user.id", target = "userId")
    @Mapping(source = "profile.user.userNameField", target = "userName")
    @Mapping(source = "profile.user.firstName", target = "firstName")
    @Mapping(source = "profile.user.lastName", target = "lastName")
    @Mapping(source = "relationship", target = "relationship")
    @Mapping(source = "followers", target = "followers")
    @Mapping(source = "following", target = "following")
    ProfileResponse toResponse(UserProfile profile, ProfileRelationshipResponse relationship,
                               Page<UserSearchResponse> followers, Page<UserSearchResponse> following);

    @Mapping(target = "bio", ignore = true)
    @Mapping(target = "education", ignore = true)
    @Mapping(target = "location", ignore = true)
    @Mapping(target = "followers", ignore = true)
    @Mapping(target = "following", ignore = true)
    @Mapping(target = "relationship", ignore = true)
    @Mapping(source = "user.id", target = "userId")
    @Mapping(source = "user.userNameField", target = "userName")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    ProfileResponse toRestrictedResponse(UserProfile profile);

    void updateFromRequest(ProfileUpdateRequest request, @MappingTarget UserProfile profile);
}
