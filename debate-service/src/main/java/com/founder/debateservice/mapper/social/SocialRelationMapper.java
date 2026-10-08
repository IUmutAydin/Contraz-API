package com.founder.debateservice.mapper.social;

import com.founder.debateservice.document.social.BlockRelationDocument;
import com.founder.debateservice.document.social.FollowRelationDocument;
import com.founder.debateservice.kafka.inbound.social.UserBlockedEvent;
import com.founder.debateservice.kafka.inbound.social.UserFollowedEvent;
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
