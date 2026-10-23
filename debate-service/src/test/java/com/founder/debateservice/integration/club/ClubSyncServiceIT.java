package com.founder.debateservice.integration.club;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.kafka.inbound.club.ClubCreatedEvent;
import com.founder.debateservice.kafka.inbound.club.ClubMembershipEvent;
import com.founder.debateservice.service.core.club.ClubSyncService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ClubSyncServiceIT extends BaseIT {

    @Autowired
    private ClubSyncService clubSyncService;

    @Test
    void syncCreated_persistsClubWithUpstreamIdAndAllowsMembershipProjection() {
        var event = new ClubCreatedEvent(514, "Club", "Description", "Rules", "banner",
                "PRIVATE", 42, false);

        clubSyncService.syncCreated(event);
        clubSyncService.syncMembership(new ClubMembershipEvent(9001, event.clubId(), 84,
                "First", "Last", "user", null, "MEMBER", "ACCEPTED", event.title(),
                42, List.of(84)));

        var clubId = jdbcTemplate.queryForObject(
                "SELECT club_id FROM clubs WHERE club_id = ?", Integer.class, event.clubId());
        var membershipCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM club_memberships WHERE club_id = ? AND user_id = ?",
                Integer.class, event.clubId(), 84);

        assertThat(clubId).isEqualTo(event.clubId());
        assertThat(membershipCount).isEqualTo(1);
    }
}
