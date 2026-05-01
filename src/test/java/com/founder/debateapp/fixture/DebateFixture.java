package com.founder.debateapp.fixture;

import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.user.User;
import java.time.Instant;
import java.util.HashSet;

public class DebateFixture {

    public static Debate.DebateBuilder builder() {
        return Debate.builder()
                .title("Test Debate")
                .slug("test-debate-123")
                .description("Test description")
                .topic("Test topic")
                .status(DebateStatus.DRAFT)
                .format(DebateFormat.FREE_FOR_ALL)
                .visibility(DebateVisibility.PUBLIC)
                .language("tr")
                .maxParticipants(10)
                .minUpvotesToWin(5)
                .durationMinutes(60)
                .tags(new HashSet<>());
    }

    public static Debate defaultDebate(User creator) {
        return builder().creator(creator).build();
    }

    public static Debate withId(Integer id, User creator) {
        return builder().id(id).creator(creator).build();
    }

    public static Debate liveDebate(Integer id, User creator) {
        return builder().id(id).creator(creator).status(DebateStatus.LIVE).startedAt(Instant.now()).build();
    }

    public static Debate completedDebate(Integer id, User creator) {
        return builder().id(id).creator(creator).status(DebateStatus.COMPLETED)
                .startedAt(Instant.now().minusSeconds(3600))
                .endedAt(Instant.now()).build();
    }

    public static Debate inviteOnlyDebateWithId(Integer id, User creator) {
        return builder().id(id).creator(creator).visibility(DebateVisibility.INVITE_ONLY).build();
    }

    public static Debate inviteOnlyDebate(Integer id, User creator) {
        return builder().id(id).creator(creator).visibility(DebateVisibility.INVITE_ONLY).build();
    }
}
