package com.founder.debateservice.mapper.livekit;

import com.founder.debateservice.service.livekit.VoiceAttributesState;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import java.util.LinkedHashMap;
import java.util.Map;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface VoiceAttributesMapper {

    String SCHEMA_VERSION_KEY = "cz.v";
    String ROLE_KEY = "cz.role";
    String SIDE_KEY = "cz.side";
    String MIC_KEY = "cz.mic";
    String MIC_BY_KEY = "cz.micBy";
    String MIC_AT_KEY = "cz.micAt";
    String HAND_KEY = "cz.hand";
    String HAND_AT_KEY = "cz.handAt";
    String BUDGET_KEY = "cz.budget";
    String BUDGET_LEFT_KEY = "cz.budgetLeft";
    String TRACK_KEY = "cz.track";

    String SCHEMA_VERSION = "1";
    String MIC_GRANTED = "GRANTED";
    String MIC_REVOKED = "REVOKED";
    String HAND_RAISED = "1";
    String HAND_LOWERED = "0";

    default Map<String, String> toAttributes(VoiceAttributesState state) {
        Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put(SCHEMA_VERSION_KEY, SCHEMA_VERSION);
        if (state == null) {
            return attributes;
        }
        if (state.role() != null) attributes.put(ROLE_KEY, state.role());
        if (state.side() != null) attributes.put(SIDE_KEY, state.side());
        if (state.mic() != null) attributes.put(MIC_KEY, state.mic());
        if (state.micBy() != null) attributes.put(MIC_BY_KEY, String.valueOf(state.micBy()));
        if (state.micAt() != null) attributes.put(MIC_AT_KEY, String.valueOf(state.micAt()));
        if (state.hand() != null) attributes.put(HAND_KEY, String.valueOf(state.hand()));
        if (state.handAt() != null) attributes.put(HAND_AT_KEY, String.valueOf(state.handAt()));
        if (state.budget() != null) attributes.put(BUDGET_KEY, String.valueOf(state.budget()));
        if (state.budgetLeft() != null) attributes.put(BUDGET_LEFT_KEY, String.valueOf(state.budgetLeft()));
        if (state.track() != null) attributes.put(TRACK_KEY, state.track());
        return attributes;
    }

    default Map<String, String> toInitialAttributes(String role, String side, int budgetSeconds) {
        return toAttributes(VoiceAttributesState.builder()
                .role(role)
                .side(side)
                .mic(MIC_REVOKED)
                .hand(0)
                .budget(budgetSeconds)
                .budgetLeft(budgetSeconds)
                .build());
    }
}
