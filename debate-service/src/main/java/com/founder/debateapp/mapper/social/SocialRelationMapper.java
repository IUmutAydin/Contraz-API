package com.founder.debateapp.mapper.social;

import com.founder.debateapp.document.social.BlockRelationDocument;
import com.founder.debateapp.document.social.FollowRelationDocument;
import com.founder.debateapp.kafka.inbound.social.UserBlockedEvent;
import com.founder.debateapp.kafka.inbound.social.UserFollowedEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SocialRelationMapper {

    @Mapping(target = "id", ignore = true)
    FollowRelationDocument toFollowDocument(UserFollowedEvent event);

    @Mapping(target = "id", ignore = true)
    BlockRelationDocument toBlockDocument(UserBlockedEvent event);
}
