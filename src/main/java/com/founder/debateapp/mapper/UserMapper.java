package com.founder.debateapp.mapper;

import com.founder.debateapp.dto.request.auth.RegistrationRequest;
import com.founder.debateapp.dto.request.user.UserPatchRequest;
import com.founder.debateapp.dto.request.user.UserUpdateRequest;
import com.founder.debateapp.dto.response.user.UserResponse;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.dto.request.user.UserProfilePatchRequest;
import com.founder.debateapp.dto.request.user.UserProfileUpdateRequest;
import com.founder.debateapp.dto.response.user.UserProfileResponse;
import com.founder.debateapp.entity.user.UserProfile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
        unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserMapper {

    @Mapping(target = "password", ignore = true)
    @Mapping(target = "roles", ignore = true)
    @Mapping(target = "accountLocked", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "tokens", ignore = true)
    User toUser(RegistrationRequest request);

    @Mapping(target = "userName", expression = "java(user.getUserNameField())")
    UserResponse toResponse(User user);

    @Mapping(target = "password", ignore = true)
    @Mapping(target = "roles", ignore = true)
    @Mapping(target = "accountLocked", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "tokens", ignore = true)
    void updateFromRequest(UserUpdateRequest request, @MappingTarget User user);

    @Mapping(target = "password", ignore = true)
    @Mapping(target = "roles", ignore = true)
    @Mapping(target = "accountLocked", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "tokens", ignore = true)
    @Mapping(target = "email", ignore = true)
    void patchFromRequest(UserPatchRequest request, @MappingTarget User user);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "user", ignore = true)
    UserProfile toProfileEntity(UserProfileUpdateRequest request);

    @Mapping(target = "userId", source = "user.id")
    UserProfileResponse toProfileResponse(UserProfile profile);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "user", ignore = true)
    void updateProfileFromRequest(UserProfileUpdateRequest request, @MappingTarget UserProfile profile);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "user", ignore = true)
    void patchProfileFromRequest(UserProfilePatchRequest request, @MappingTarget UserProfile profile);
}
