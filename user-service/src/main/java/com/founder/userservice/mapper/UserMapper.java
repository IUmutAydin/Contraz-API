package com.founder.userservice.mapper;

import com.founder.userservice.dto.request.RegistrationRequest;
import com.founder.userservice.dto.request.UserPatchRequest;
import com.founder.userservice.dto.request.UserUpdateRequest;
import com.founder.userservice.dto.response.UserResponse;
import com.founder.userservice.entity.user.User;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
        unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserMapper {

    User toUser(RegistrationRequest request);

    UserResponse toResponse(User user);

    void updateFromRequest(UserUpdateRequest request, @MappingTarget User user);

    void patchFromRequest(UserPatchRequest request, @MappingTarget User user);
}
