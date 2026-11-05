package com.founder.debateservice.mapper.document;

import com.founder.debateservice.document.debate.DebateArgumentDocument;
import com.founder.debateservice.document.debate.DebateMessageDocument;
import com.founder.debateservice.document.debate.DebateReactionDocument;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.*;
import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.dto.response.debate.*;
import com.founder.debateservice.dto.response.debate.InviteCandidateResponse;
import com.founder.debateservice.kafka.inbound.user.UserCreatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserReactivatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserUpdatedEvent;
import com.founder.debateservice.event.debate.DebateCreatedEvent;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.event.participant.ParticipantInvitedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinRequestedEvent;
import org.mapstruct.Mapper;
import org.mapstruct.AfterMapping;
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

    InviteCandidateResponse toInviteCandidateResponse(UserProfileDocument profile);

    UserEmbed toUserEmbed(ParticipantJoinedEvent event);

    UserEmbed toUserEmbed(ParticipantInvitedEvent event);

    UserEmbed toUserEmbed(ParticipantJoinRequestedEvent event);

    @Mapping(source = "user", target = "user")
    @Mapping(target = "replyTo", ignore = true)
    @Mapping(target = "reactionCounts", ignore = true)
    ArgumentResponse toArgumentResponse(DebateArgumentDocument doc);

    default ArgumentResponse toArgumentResponse(DebateArgumentDocument doc, Map<String, Integer> reactionCounts, String myReaction) {
        return toArgumentResponse(doc, null, reactionCounts, myReaction);
    }

    default ArgumentResponse toArgumentResponse(DebateArgumentDocument doc,
                                                ReplyPreviewResponse replyTo,
                                                Map<String, Integer> reactionCounts,
                                                String myReaction) {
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
                .myReaction(myReaction)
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
                .user(toReplyUserInfo(doc.getUser()))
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
                .user(toReplyUserInfo(doc.getUser()))
                .side(doc.getSide())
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
                .club(toClubInfo(doc.getClub()))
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
                .maxDebaters(doc.getMaxDebaters())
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
                .club(toClubInfo(doc.getClub()))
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

    @AfterMapping
    default void setClubFromCreatedEvent(DebateCreatedEvent event,
                                         @MappingTarget DebateSessionDocument document) {
        document.setClub(event.clubId() == null ? null : toClubEmbed(event));
    }

    @Mapping(source = "clubId", target = "clubId")
    @Mapping(source = "clubTitle", target = "title")
    @Mapping(source = "clubBannerRef", target = "bannerRef")
    ClubEmbed toClubEmbed(DebateCreatedEvent event);

    @Mapping(source = "clubId", target = "clubId")
    @Mapping(source = "clubTitle", target = "title")
    @Mapping(source = "clubBannerRef", target = "bannerRef")
    void updateClubFromEvent(DebateUpdatedEvent event, @MappingTarget ClubEmbed club);

    @Mapping(source = "clubId", target = "clubId")
    @Mapping(source = "clubTitle", target = "title")
    @Mapping(source = "clubBannerRef", target = "bannerRef")
    ClubEmbed toClubEmbed(DebateUpdatedEvent event);

    default ClubInfo toClubInfo(ClubEmbed club) {
        if (club == null || club.getClubId() == null) return null;
        return ClubInfo.builder()
                .clubId(club.getClubId())
                .title(club.getTitle())
                .bannerRef(club.getBannerRef())
                .build();
    }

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
    @Mapping(target = "accountStatus", expression = "java(event.enabled() ? \"ACTIVE\" : \"PENDING_ACTIVATION\")")
    UserProfileDocument toUserProfileDocument(UserCreatedEvent event);

    @Mapping(source = "userId", target = "userId")
    @Mapping(source = "enabled", target = "enabled")
    @Mapping(target = "accountStatus", constant = "ACTIVE")
    UserProfileDocument toUserProfileDocument(UserUpdatedEvent event);

    @Mapping(source = "userId", target = "userId")
    @Mapping(source = "enabled", target = "enabled")
    @Mapping(target = "accountStatus", constant = "ACTIVE")
    UserProfileDocument toUserProfileDocument(UserReactivatedEvent event);

    default ChatPageResponse toChatPageResponse(List<ChatMessageResponse> messages, boolean hasOlder, boolean hasNewer) {
        return new ChatPageResponse(messages, hasOlder, hasNewer);
    }

    default ArgumentPageResponse toArgumentPageResponse(List<ArgumentResponse> arguments, boolean hasOlder, boolean hasNewer) {
        return new ArgumentPageResponse(arguments, hasOlder, hasNewer);
    }
}
