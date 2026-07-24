package com.founder.debateapp.mapper;

import com.founder.debateapp.document.debate.DebateArgumentDocument;
import com.founder.debateapp.document.debate.DebateMessageDocument;
import com.founder.debateapp.document.debate.DebateReactionDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.*;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.dto.response.debate.*;
import com.founder.debateapp.kafka.inbound.UserCreatedEvent;
import com.founder.debateapp.kafka.inbound.UserUpdatedEvent;
import com.founder.debateapp.event.DebateCreatedEvent;
import com.founder.debateapp.event.DebateUpdatedEvent;
import com.founder.debateapp.event.ParticipantInvitedEvent;
import com.founder.debateapp.event.ParticipantJoinedEvent;
import com.founder.debateapp.event.ParticipantJoinRequestedEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import java.util.List;
import java.util.Map;

@Mapper(componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.IGNORE,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface DocumentMapper {

    UserEmbed toUserEmbed(UserProfileDocument profile);

    UserEmbed toUserEmbed(ParticipantJoinedEvent event);

    UserEmbed toUserEmbed(ParticipantInvitedEvent event);

    UserEmbed toUserEmbed(ParticipantJoinRequestedEvent event);

    @Mapping(source = "user", target = "user")
    @Mapping(target = "replyTo", ignore = true)
    @Mapping(target = "reactionCounts", ignore = true)
    ArgumentResponse toArgumentResponse(DebateArgumentDocument doc);

    default ArgumentResponse toArgumentResponse(DebateArgumentDocument doc, Map<String, Integer> reactionCounts) {
        return toArgumentResponse(doc, null, reactionCounts);
    }

    default ArgumentResponse toArgumentResponse(DebateArgumentDocument doc,
                                                ReplyPreviewResponse replyTo,
                                                Map<String, Integer> reactionCounts) {
        return ArgumentResponse.builder()
                .argumentId(doc.getArgumentId())
                .participantId(doc.getParticipantId())
                .user(new ArgumentResponse.UserInfo(
                        doc.getUser().getUserId(),
                        doc.getUser().getFirstName(),
                        doc.getUser().getLastName(),
                        doc.getUser().getUserName(),
                        doc.getUser().getProfilePictureId()))
                .side(doc.getSide())
                .content(doc.getContent())
                .replyTo(replyTo)
                .createdAt(doc.getCreatedAt())
                .updatedAt(doc.getUpdatedAt())
                .reactionCounts(reactionCounts != null ? reactionCounts : Map.of())
                .build();
    }

    @Mapping(source = "user", target = "user")
    ReactionResponse toReactionResponse(DebateReactionDocument doc);

    @Mapping(source = "user", target = "user")
    @Mapping(target = "replyTo", ignore = true)
    ChatMessageResponse toChatMessageResponse(DebateMessageDocument doc);

    @Mapping(source = "doc.messageId", target = "messageId")
    @Mapping(source = "doc.user", target = "user")
    @Mapping(source = "doc.content", target = "content")
    @Mapping(source = "replyTo", target = "replyTo")
    @Mapping(source = "doc.createdAt", target = "createdAt")
    @Mapping(source = "doc.editedAt", target = "editedAt")
    @Mapping(source = "doc.deleted", target = "deleted")
    ChatMessageResponse toChatMessageResponse(DebateMessageDocument doc, ReplyPreviewResponse replyTo);

    default ReplyPreviewResponse toChatReplyPreview(DebateMessageDocument doc) {
        if (doc == null) return null;
        return ReplyPreviewResponse.builder()
                .id(doc.getMessageId())
                .user(doc.isDeleted() ? null : toReplyUserInfo(doc.getUser()))
                .content(doc.isDeleted() ? null : doc.getContent())
                .createdAt(doc.getCreatedAt())
                .updatedAt(doc.getEditedAt())
                .deleted(doc.isDeleted())
                .build();
    }

    default ReplyPreviewResponse toArgumentReplyPreview(DebateArgumentDocument doc) {
        if (doc == null) return null;
        return ReplyPreviewResponse.builder()
                .id(doc.getArgumentId())
                .user(doc.isDeleted() ? null : toReplyUserInfo(doc.getUser()))
                .side(doc.isDeleted() ? null : doc.getSide())
                .content(doc.isDeleted() ? null : doc.getContent())
                .createdAt(doc.getCreatedAt())
                .updatedAt(doc.getUpdatedAt())
                .deleted(doc.isDeleted())
                .build();
    }

    default ReplyPreviewResponse.UserInfo toReplyUserInfo(UserEmbed user) {
        if (user == null) return null;
        return new ReplyPreviewResponse.UserInfo(
                user.getUserId(),
                user.getFirstName(),
                user.getLastName(),
                user.getUserName(),
                user.getProfilePictureId());
    }

    default ReplyPreviewResponse toDeletedReplyPreview(String id) {
        return ReplyPreviewResponse.builder()
                .id(id)
                .deleted(true)
                .build();
    }

    @Mapping(source = "participantId", target = "id")
    @Mapping(source = "user", target = "user")
    ParticipantResponse toParticipantResponse(ParticipantItem item);

    DebateListResponse.CreatorInfo toCreatorInfo(UserEmbed embed);

    default DebateListResponse toListResponse(DebateSessionDocument doc, int participantCount, int sideCount) {
        return DebateListResponse.builder()
                .debateId(doc.getDebateId())
                .title(doc.getTitle())
                .status(doc.getStatus())
                .format(doc.getFormat())
                .visibility(doc.getVisibility())
                .tags(doc.getTags())
                .creator(toCreatorInfo(doc.getCreator()))
                .createdAt(doc.getCreatedAt())
                .participantCount(participantCount)
                .sideCount(sideCount)
                .build();
    }

    default DebateDetailResponse toDetailResponse(DebateSessionDocument doc, int participantCount, int sideCount) {
        return DebateDetailResponse.builder()
                .id(doc.getDebateId())
                .title(doc.getTitle())
                .description(doc.getDescription())
                .status(doc.getStatus())
                .format(doc.getFormat())
                .visibility(doc.getVisibility())
                .language(doc.getLanguage())
                .maxParticipants(doc.getMaxParticipants())
                .scheduledAt(doc.getScheduledAt())
                .startedAt(doc.getStartedAt())
                .endedAt(doc.getEndedAt())
                .durationMinutes(doc.getDurationMinutes())
                .rules(doc.getRules())
                .tags(doc.getTags())
                .creator(DebateDetailResponse.CreatorInfo.builder()
                        .userId(doc.getCreator().getUserId())
                        .firstName(doc.getCreator().getFirstName())
                        .lastName(doc.getCreator().getLastName())
                        .userName(doc.getCreator().getUserName())
                        .profilePictureId(doc.getCreator().getProfilePictureId())
                        .build())
                .createdAt(doc.getCreatedAt())
                .updatedAt(doc.getUpdatedAt())
                .participantCount(participantCount)
                .sideCount(sideCount)
                .build();
    }

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "startedAt", ignore = true)
    @Mapping(target = "endedAt", ignore = true)
    @Mapping(target = "deleted", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    DebateSessionDocument toDebateSessionDocument(DebateCreatedEvent event, UserEmbed creator);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "debateId", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "startedAt", ignore = true)
    @Mapping(target = "endedAt", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    void updateFromEvent(DebateUpdatedEvent event, @MappingTarget DebateSessionDocument doc);

    ParticipantItem toParticipantItem(Integer participantId, UserEmbed user, String side, String role, String status);

    @Mapping(source = "userId", target = "userId")
    @Mapping(source = "enabled", target = "enabled")
    @Mapping(target = "deleted", expression = "java(false)")
    UserProfileDocument toUserProfileDocument(UserCreatedEvent event);

    @Mapping(source = "userId", target = "userId")
    @Mapping(source = "enabled", target = "enabled")
    UserProfileDocument toUserProfileDocument(UserUpdatedEvent event);

    default ChatPageResponse toChatPageResponse(List<ChatMessageResponse> messages, boolean hasOlder, boolean hasNewer) {
        return new ChatPageResponse(messages, hasOlder, hasNewer);
    }

    default ArgumentPageResponse toArgumentPageResponse(List<ArgumentResponse> arguments, boolean hasOlder, boolean hasNewer) {
        return new ArgumentPageResponse(arguments, hasOlder, hasNewer);
    }
}
