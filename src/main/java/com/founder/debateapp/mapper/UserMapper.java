package com.founder.debateapp.mapper;

import com.founder.debateapp.dto.request.auth.RegistrationRequest;
import com.founder.debateapp.entity.user.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface UserMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "roles", ignore = true)
    @Mapping(target = "accountLocked", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    User toUser(RegistrationRequest request);
}
