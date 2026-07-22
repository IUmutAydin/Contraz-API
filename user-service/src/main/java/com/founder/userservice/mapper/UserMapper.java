package com.founder.userservice.mapper;

import com.founder.userservice.dto.request.RegistrationRequest;
import com.founder.userservice.dto.request.UserPatchRequest;
import com.founder.userservice.dto.request.UserUpdateRequest;
import com.founder.userservice.dto.response.UserResponse;
import com.founder.userservice.dto.response.UserSearchResponse;
import com.founder.userservice.entity.user.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
        unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserMapper {

    @Mapping(target = "userName", source = "userName")
    User toUser(RegistrationRequest request);

    @Mapping(target = "userName", source = "userNameField")
    UserResponse toResponse(User user);

    @Mapping(target = "userId", source = "id")
    @Mapping(target = "userName", source = "userNameField")
    @Mapping(target = "profilePictureId", source = "profile.profilePictureId")
    UserSearchResponse toSearchResponse(User user);

    @Mapping(target = "userName", source = "userName")
    void updateFromRequest(UserUpdateRequest request, @MappingTarget User user);

    @Mapping(target = "userName", source = "userName")
    void patchFromRequest(UserPatchRequest request, @MappingTarget User user);
}
