package com.founder.debateservice.event.participant;

import java.util.List;

public record ParticipantDeclinedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String side,
        String role,
        String status,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId,
        List<Integer> recipientUserIds,
        String debateTitle
) {}
