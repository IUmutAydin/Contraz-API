package com.founder.userservice.mapper.user;

import com.founder.userservice.dto.request.authentication.RegistrationRequest;
import com.founder.userservice.dto.request.user.UserPatchRequest;
import com.founder.userservice.dto.request.user.UserUpdateRequest;
import com.founder.userservice.dto.response.user.LoginMethod;
import com.founder.userservice.dto.response.user.UserResponse;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.entity.role.Role;
import com.founder.userservice.entity.user.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.ValueMapping;

import java.util.EnumSet;
import java.util.List;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
        unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserMapper {

    @Mapping(target = "userName", source = "userName")
    User toUser(RegistrationRequest request);

    @Mapping(target = "userName", source = "userNameField")
    @Mapping(target = "loginMethods", expression = "java(toLoginMethods(user))")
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

    default List<LoginMethod> toLoginMethods(User user) {
        var loginMethods = EnumSet.noneOf(LoginMethod.class);
        if (user.getPassword() != null) {
            loginMethods.add(LoginMethod.PASSWORD);
        }
        if (user.getOauthIdentities() != null) {
            loginMethods.addAll(user.getOauthIdentities().stream()
                    .filter(identity -> !identity.isDeleted())
                    .map(identity -> toLoginMethod(identity.getProvider()))
                    .toList());
        }
        return List.copyOf(loginMethods);
    }

    @ValueMapping(source = "GOOGLE", target = "GOOGLE")
    @ValueMapping(source = "APPLE", target = "APPLE")
    LoginMethod toLoginMethod(OAuthProvider provider);

    @Mapping(target = "userName", source = "userName")
    void updateFromRequest(UserUpdateRequest request, @MappingTarget User user);

    @Mapping(target = "userName", source = "userName")
    void patchFromRequest(UserPatchRequest request, @MappingTarget User user);
}
