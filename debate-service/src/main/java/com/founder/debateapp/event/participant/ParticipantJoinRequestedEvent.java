package com.founder.debateapp.event.participant;

import java.util.List;

public record ParticipantJoinRequestedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId,
        String side,
        String role,
        String status,
        List<Integer> recipientUserIds,
        String debateTitle
) {}
