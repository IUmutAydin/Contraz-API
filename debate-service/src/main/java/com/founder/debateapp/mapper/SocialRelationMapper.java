package com.founder.debateapp.mapper;

import com.founder.debateapp.document.social.BlockRelationDocument;
import com.founder.debateapp.document.social.FollowRelationDocument;
import com.founder.debateapp.kafka.inbound.UserBlockedEvent;
import com.founder.debateapp.kafka.inbound.UserFollowedEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SocialRelationMapper {

    default String map(java.util.UUID eventId) {
        return eventId == null ? null : eventId.toString();
    }

    @Mapping(target = "id", ignore = true)
    FollowRelationDocument toFollowDocument(UserFollowedEvent event);

    @Mapping(target = "id", ignore = true)
    BlockRelationDocument toBlockDocument(UserBlockedEvent event);
}
