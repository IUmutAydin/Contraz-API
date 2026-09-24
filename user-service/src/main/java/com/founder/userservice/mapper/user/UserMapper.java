package com.founder.userservice.mapper.user;

import com.founder.userservice.dto.request.authentication.RegistrationRequest;
import com.founder.userservice.dto.request.user.UserPatchRequest;
import com.founder.userservice.dto.request.user.UserUpdateRequest;
import com.founder.userservice.dto.response.user.UserResponse;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import com.founder.userservice.entity.role.Role;
import com.founder.userservice.entity.user.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import java.util.List;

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

    default List<String> toRoleNames(List<Role> roles) {
        return roles.stream()
                .map(Role::getName)
                .toList();
    }

    @Mapping(target = "userName", source = "userName")
    void updateFromRequest(UserUpdateRequest request, @MappingTarget User user);

    @Mapping(target = "userName", source = "userName")
    void patchFromRequest(UserPatchRequest request, @MappingTarget User user);
}
