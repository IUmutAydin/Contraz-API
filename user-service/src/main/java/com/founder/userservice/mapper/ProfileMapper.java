package com.founder.userservice.mapper;

import com.founder.userservice.dto.request.ProfileUpdateRequest;
import com.founder.userservice.dto.response.ProfileResponse;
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

    void updateFromRequest(ProfileUpdateRequest request, @MappingTarget UserProfile profile);
}
