package com.founder.fileservice.mapper;

import com.founder.fileservice.dto.response.ProfilePictureResponse;
import com.founder.fileservice.entity.ProfilePictureMetadata;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ProfilePictureMapper {

    @Mapping(target = "downloadUrl", ignore = true)
    @Mapping(target = "uploadUrl", ignore = true)
    ProfilePictureResponse toResponse(ProfilePictureMetadata metadata);

    @Mapping(target = "downloadUrl", source = "downloadUrl")
    @Mapping(target = "uploadUrl", ignore = true)
    ProfilePictureResponse toResponseWithDownloadUrl(ProfilePictureMetadata metadata, String downloadUrl);

    @Mapping(target = "downloadUrl", ignore = true)
    @Mapping(target = "uploadUrl", source = "uploadUrl")
    ProfilePictureResponse toResponseWithUploadUrl(ProfilePictureMetadata metadata, String uploadUrl);
}
