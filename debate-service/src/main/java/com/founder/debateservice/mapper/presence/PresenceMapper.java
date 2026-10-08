package com.founder.debateservice.mapper.presence;

import com.founder.debateservice.document.redis.CachedPresenceDocument;
import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.dto.response.presence.PresenceUserResponse;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import java.util.Map;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PresenceMapper {

    default PresenceUserResponse toResponse(
            CachedPresenceDocument doc,
            CachedUserProfileDocument profile,
            Map<Integer, String> debateTitles) {

        return PresenceUserResponse.builder()
                .userId(doc.getUserId())
                .firstName(profile != null ? profile.getFirstName() : null)
                .lastName(profile != null ? profile.getLastName() : null)
                .userName(profile != null ? profile.getUsername() : null)
                .profilePictureId(profile != null ? profile.getProfilePictureId() : null)
                .debateId(doc.getCurrentDebate())
                .debateTitle(resolveDebateTitle(doc.getCurrentDebate(), debateTitles))
                .build();
    }

    private String resolveDebateTitle(Integer debateId, Map<Integer, String> debateTitles) {
        if (debateId == null || debateTitles == null) return null;
        return debateTitles.get(debateId);
    }
}
