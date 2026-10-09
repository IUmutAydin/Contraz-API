package com.founder.userservice.mapper.oauth;

import com.founder.userservice.dto.request.authentication.OAuthOnboardingRequest;
import com.founder.userservice.entity.user.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface OAuthUserMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "firstName", source = "request.firstName")
    @Mapping(target = "lastName", source = "request.lastName")
    @Mapping(target = "userName", source = "request.userName")
    @Mapping(target = "birthDate", source = "request.birthDate")
    @Mapping(target = "email", source = "email")
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "roles", ignore = true)
    @Mapping(target = "tokens", ignore = true)
    @Mapping(target = "profile", ignore = true)
    @Mapping(target = "accountLocked", constant = "false")
    @Mapping(target = "accountLockedUntil", ignore = true)
    @Mapping(target = "enabled", constant = "true")
    @Mapping(target = "accountStatus", constant = "ACTIVE")
    User toActiveUser(OAuthOnboardingRequest request, String email);
}
