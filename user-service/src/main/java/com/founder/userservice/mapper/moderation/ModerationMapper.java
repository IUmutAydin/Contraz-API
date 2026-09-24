package com.founder.userservice.mapper.moderation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.userservice.dto.response.moderation.ModerationContentActionResponse;
import com.founder.userservice.dto.response.moderation.ModerationReportResponse;
import com.founder.userservice.dto.response.moderation.ModerationUserActionResponse;
import com.founder.userservice.entity.moderation.ModerationContentAction;
import com.founder.userservice.entity.moderation.ModerationReport;
import com.founder.userservice.entity.moderation.ModerationUserAction;
import com.founder.userservice.exception.error.moderation.ModerationException;
import com.founder.userservice.kafka.inbound.moderation.ModerationReportCreatedEvent;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.MODERATION_EVIDENCE_FAILED;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ModerationMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "sourceRequestId", source = "requestId")
    @Mapping(target = "targetType", source = "category")
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "evidence", source = "evidence")
    ModerationReport toReport(ModerationReportCreatedEvent event);

    @Mapping(target = "evidence", source = "evidence", qualifiedByName = "toJsonNode")
    ModerationReportResponse toResponse(ModerationReport report, @Context ObjectMapper objectMapper);

    ModerationContentActionResponse toResponse(ModerationContentAction action);

    ModerationUserActionResponse toResponse(ModerationUserAction action);

    @Named("toJsonNode")
    default JsonNode toJsonNode(String evidence, @Context ObjectMapper objectMapper) {
        try {
            return objectMapper.readTree(evidence == null || evidence.isBlank() ? "{}" : evidence);
        } catch (JsonProcessingException exception) {
            throw new ModerationException(MODERATION_EVIDENCE_FAILED, exception);
        }
    }
}
