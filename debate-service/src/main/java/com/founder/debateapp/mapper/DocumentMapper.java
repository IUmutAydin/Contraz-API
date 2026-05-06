package com.founder.debateapp.mapper;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.*;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.dto.response.debate.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface DocumentMapper {

    @Mapping(source = "userId", target = "userId")
    @Mapping(source = "firstName", target = "firstName")
    @Mapping(source = "lastName", target = "lastName")
    @Mapping(source = "userName", target = "userName")
    UserEmbed toUserEmbed(UserProfileDocument profile);

    @Mapping(source = "user.userId", target = "userId")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    @Mapping(source = "user.userName", target = "userName")
    ArgumentResponse toArgumentResponse(ArgumentItem item);

    @Mapping(source = "user.userId", target = "userId")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    @Mapping(source = "user.userName", target = "userName")
    ReactionResponse toReactionResponse(ReactionItem item);

    @Mapping(source = "user.userId", target = "userId")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    @Mapping(source = "user.userName", target = "userName")
    ChatMessageResponse toChatMessageResponse(MessageItem item);

    @Mapping(source = "participantId", target = "id")
    @Mapping(source = "user.userId", target = "userId")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    @Mapping(source = "user.userName", target = "userName")
    ParticipantResponse toParticipantResponse(ParticipantItem item);

    @Mapping(source = "doc.creator.firstName", target = "creatorFirstName")
    @Mapping(source = "doc.creator.lastName", target = "creatorLastName")
    @Mapping(source = "doc.creator.userName", target = "creatorUserName")
    DebateListResponse toListResponse(DebateSessionDocument doc, int participantCount);

    @Mapping(source = "doc.creator.userId", target = "creatorId")
    @Mapping(source = "doc.creator.firstName", target = "creatorFirstName")
    @Mapping(source = "doc.creator.lastName", target = "creatorLastName")
    @Mapping(source = "doc.creator.userName", target = "creatorUserName")
    DebateDetailResponse toDetailResponse(DebateSessionDocument doc, int participantCount);

    default ChatPageResponse toChatPageResponse(List<ChatMessageResponse> messages, boolean hasOlder, boolean hasNewer) {
        return new ChatPageResponse(messages, hasOlder, hasNewer);
    }

    default ArgumentPageResponse toArgumentPageResponse(List<ArgumentResponse> arguments, boolean hasOlder, boolean hasNewer) {
        return new ArgumentPageResponse(arguments, hasOlder, hasNewer);
    }
}
