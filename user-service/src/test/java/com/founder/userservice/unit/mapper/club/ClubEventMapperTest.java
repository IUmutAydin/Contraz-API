package com.founder.userservice.unit.mapper.club;

import com.founder.userservice.entity.club.Club;
import com.founder.userservice.entity.club.ClubMembership;
import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import com.founder.userservice.entity.club.ClubVisibility;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.mapper.club.ClubEventMapperImpl;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClubEventMapperTest {

    private final ClubEventMapperImpl mapper = new ClubEventMapperImpl();

    @Test
    void toCreatedEvent_containsClubSnapshot() {
        var club = club();

        var event = mapper.toCreatedEvent(club);

        assertThat(event.clubId()).isEqualTo(10);
        assertThat(event.title()).isEqualTo("Club");
        assertThat(event.description()).isEqualTo("Description");
        assertThat(event.rules()).isEqualTo("Rules");
        assertThat(event.bannerRef()).isEqualTo("banner-1");
        assertThat(event.visibility()).isEqualTo(ClubVisibility.PRIVATE);
        assertThat(event.creatorUserId()).isEqualTo(1);
        assertThat(event.deleted()).isFalse();
    }

    @Test
    void toJoinedEvent_containsMemberSnapshotAndActor() {
        var club = club();
        var member = User.builder().id(2).firstName("Ada").lastName("Lovelace")
                .userName("ada").email("ada@example.com")
                .profile(UserProfile.builder().profilePictureId("picture-2").build())
                .build();
        var membership = ClubMembership.builder()
                .id(20)
                .club(club)
                .user(member)
                .role(ClubMembershipRole.MEMBER)
                .status(ClubMembershipStatus.ACCEPTED)
                .build();

        var event = mapper.toJoinedEvent(membership, club, member, 1);

        assertThat(event.membershipId()).isEqualTo(20);
        assertThat(event.clubId()).isEqualTo(10);
        assertThat(event.userId()).isEqualTo(2);
        assertThat(event.userFirstName()).isEqualTo("Ada");
        assertThat(event.userLastName()).isEqualTo("Lovelace");
        assertThat(event.userName()).isEqualTo("ada");
        assertThat(event.profilePictureId()).isEqualTo("picture-2");
        assertThat(event.role()).isEqualTo(ClubMembershipRole.MEMBER);
        assertThat(event.status()).isEqualTo(ClubMembershipStatus.ACCEPTED);
        assertThat(event.clubTitle()).isEqualTo("Club");
        assertThat(event.actorUserId()).isEqualTo(1);
    }

    private Club club() {
        return Club.builder()
                .id(10)
                .title("Club")
                .description("Description")
                .rules("Rules")
                .bannerRef("banner-1")
                .visibility(ClubVisibility.PRIVATE)
                .creatorUserId(1)
                .build();
    }
}
