package com.founder.debateservice.service.livekit;

import java.util.Set;

public record VoiceSpeakerSnapshot(int activeSpeakerCount, Set<String> grantedIdentities) {

    public boolean isGranted(Integer userId) {
        return grantedIdentities.contains(String.valueOf(userId));
    }

    public static VoiceSpeakerSnapshot empty() {
        return new VoiceSpeakerSnapshot(0, Set.of());
    }
}
