package com.founder.fileservice.mapper;

import com.founder.fileservice.dto.response.DebateFileResponse;
import com.founder.fileservice.entity.DebateFileMetadata;
import com.founder.fileservice.event.FileDeletedEvent;
import com.founder.fileservice.event.FileUploadedEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface DebateFileMapper {

    @Mapping(target = "downloadUrl", ignore = true)
    @Mapping(target = "uploadUrl", ignore = true)
    DebateFileResponse toResponse(DebateFileMetadata metadata);

    @Mapping(target = "downloadUrl", source = "downloadUrl")
    @Mapping(target = "uploadUrl", ignore = true)
    DebateFileResponse toResponseWithDownloadUrl(DebateFileMetadata metadata, String downloadUrl);

    @Mapping(target = "downloadUrl", ignore = true)
    @Mapping(target = "uploadUrl", source = "uploadUrl")
    DebateFileResponse toResponseWithUploadUrl(DebateFileMetadata metadata, String uploadUrl);

    @Mapping(source = "id", target = "fileId")
    FileUploadedEvent toUploadedEvent(DebateFileMetadata metadata);

    @Mapping(source = "id", target = "fileId")
    FileDeletedEvent toDeletedEvent(DebateFileMetadata metadata);
}
