package com.founder.fileservice.mapper;

import com.founder.fileservice.dto.response.FileResponse;
import com.founder.fileservice.entity.FileMetadata;
import com.founder.fileservice.event.FileDeletedEvent;
import com.founder.fileservice.event.FileUploadedEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface FileMapper {

    @Mapping(target = "downloadUrl", ignore = true)
    @Mapping(target = "uploadUrl", ignore = true)
    FileResponse toResponse(FileMetadata metadata);

    @Mapping(target = "downloadUrl", source = "downloadUrl")
    @Mapping(target = "uploadUrl", ignore = true)
    FileResponse toResponseWithDownloadUrl(FileMetadata metadata, String downloadUrl);

    @Mapping(target = "downloadUrl", ignore = true)
    @Mapping(target = "uploadUrl", source = "uploadUrl")
    FileResponse toResponseWithUploadUrl(FileMetadata metadata, String uploadUrl);

    @Mapping(source = "id", target = "fileId")
    FileUploadedEvent toUploadedEvent(FileMetadata metadata);

    @Mapping(source = "id", target = "fileId")
    FileDeletedEvent toDeletedEvent(FileMetadata metadata);
}
