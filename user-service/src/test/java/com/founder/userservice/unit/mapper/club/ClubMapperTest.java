package com.founder.userservice.unit.mapper.club;

import com.founder.userservice.entity.club.Club;
import com.founder.userservice.entity.club.ClubMembership;
import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import com.founder.userservice.entity.club.ClubVisibility;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.mapper.club.ClubMapperImpl;
import com.founder.userservice.mapper.club.ClubMembershipMapperImpl;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClubMapperTest {

    private final ClubMapperImpl clubMapper = new ClubMapperImpl();
    private final ClubMembershipMapperImpl membershipMapper = new ClubMembershipMapperImpl();

    @Test
    void toResponse_mapsClubFieldsAndMemberCount() {
        var club = club();

        var response = clubMapper.toResponse(club, 7L);

        assertThat(response.id()).isEqualTo(10);
        assertThat(response.title()).isEqualTo("Club");
        assertThat(response.description()).isEqualTo("Description");
        assertThat(response.rules()).isEqualTo("Rules");
        assertThat(response.bannerRef()).isEqualTo("banner-1");
        assertThat(response.visibility()).isEqualTo(ClubVisibility.PRIVATE);
        assertThat(response.creatorUserId()).isEqualTo(1);
        assertThat(response.memberCount()).isEqualTo(7);
    }

    @Test
    void toResponse_mapsMembershipIdsAndState() {
        var membership = ClubMembership.builder()
                .id(20)
                .club(club())
                .user(user(2))
                .role(ClubMembershipRole.MODERATOR)
                .status(ClubMembershipStatus.ACCEPTED)
                .build();

        var response = membershipMapper.toResponse(membership);

        assertThat(response.membershipId()).isEqualTo(20);
        assertThat(response.clubId()).isEqualTo(10);
        assertThat(response.userId()).isEqualTo(2);
        assertThat(response.userName()).isEqualTo("user2");
        assertThat(response.firstName()).isEqualTo("First");
        assertThat(response.lastName()).isEqualTo("Last");
        assertThat(response.profilePictureId()).isEqualTo("picture-2");
        assertThat(response.role()).isEqualTo(ClubMembershipRole.MODERATOR);
        assertThat(response.status()).isEqualTo(ClubMembershipStatus.ACCEPTED);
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

    private User user(Integer id) {
        return User.builder().id(id).firstName("First").lastName("Last")
                .userName("user" + id).email(id + "@example.com").enabled(true).accountLocked(false)
                .profile(UserProfile.builder().profilePictureId("picture-" + id).build())
                .build();
    }
}
