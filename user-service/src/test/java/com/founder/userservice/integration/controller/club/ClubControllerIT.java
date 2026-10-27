package com.founder.userservice.integration.controller.club;

import com.founder.userservice.config.BaseIT;
import com.founder.userservice.dto.request.club.ClubCreateRequest;
import com.founder.userservice.dto.request.club.ClubMemberInviteRequest;
import com.founder.userservice.dto.request.club.ClubUpdateRequest;
import com.founder.userservice.dto.request.user.DeleteAccountRequest;
import com.founder.userservice.entity.club.Club;
import com.founder.userservice.entity.club.ClubMembership;
import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import com.founder.userservice.entity.club.ClubVisibility;
import com.founder.userservice.entity.social.BlockRelation;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.repository.club.ClubMembershipRepository;
import com.founder.userservice.repository.club.ClubRepository;
import com.founder.userservice.repository.social.BlockRelationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ClubControllerIT extends BaseIT {

    @Autowired
    private ClubRepository clubRepository;
    @Autowired
    private ClubMembershipRepository membershipRepository;
    @Autowired
    private BlockRelationRepository blockRelationRepository;

    @Test
    void createClub_createsCreatorMembershipAndPrivateClubIsReadableByAnotherUser() throws Exception {
        var creator = saveUser("creator@example.com", "Club", "Creator");
        var reader = saveUser("reader@example.com", "Club", "Reader");
        var clubId = createClub(creator, ClubVisibility.PRIVATE);

        var membership = membershipRepository.findByClubIdAndUserId(clubId, creator.getId());
        assertThat(membership).isPresent();
        assertThat(membership.get().getRole()).isEqualTo(ClubMembershipRole.CREATOR);
        assertThat(membership.get().getStatus()).isEqualTo(ClubMembershipStatus.ACCEPTED);

        mockMvc.perform(authenticated(get("/clubs/{clubId}", clubId), reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(clubId))
                .andExpect(jsonPath("$.visibility").value("PRIVATE"))
                .andExpect(jsonPath("$.memberCount").value(1));
    }

    @Test
    void listClubs_returnsPublicAndPrivateClubsWithoutMembershipScope() throws Exception {
        var firstCreator = saveUser("first-creator@example.com", "First", "Creator");
        var secondCreator = saveUser("second-creator@example.com", "Second", "Creator");
        var reader = saveUser("list-reader@example.com", "List", "Reader");
        createClub(firstCreator, ClubVisibility.PUBLIC);
        createClub(secondCreator, ClubVisibility.PRIVATE);

        mockMvc.perform(authenticated(get("/clubs").param("size", "20"), reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[*].memberCount").value(containsInAnyOrder(1, 1)))
                .andExpect(jsonPath("$.page.totalElements").value(2));
    }

    @Test
    void listClubs_memberCountSortOrdersAcceptedCountsAcrossPages() throws Exception {
        var popularCreator = saveUser("popular-creator@example.com", "Popular", "Creator");
        var firstCreator = saveUser("tie-first@example.com", "First", "Creator");
        var secondCreator = saveUser("tie-second@example.com", "Second", "Creator");
        var firstMember = saveUser("popular-member-one@example.com", "First", "Member");
        var secondMember = saveUser("popular-member-two@example.com", "Second", "Member");
        var reader = saveUser("popular-reader@example.com", "Popular", "Reader");
        var popularId = createClub(popularCreator, "Popular Club", "Description", ClubVisibility.PUBLIC);
        var firstTieId = createClub(firstCreator, "First Tie Club", "Description", ClubVisibility.PUBLIC);
        var secondTieId = createClub(secondCreator, "Second Tie Club", "Description", ClubVisibility.PUBLIC);
        var emptyId = clubRepository.save(Club.builder()
                .title("Empty Club")
                .visibility(ClubVisibility.PUBLIC)
                .creatorUserId(reader.getId())
                .build()).getId();

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", popularId), firstMember))
                .andExpect(status().isOk());
        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", popularId), secondMember))
                .andExpect(status().isOk());

        mockMvc.perform(authenticated(get("/clubs")
                        .param("sort", "memberCount,desc")
                        .param("size", "2")
                        .param("page", "0"), reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(popularId))
                .andExpect(jsonPath("$.content[0].memberCount").value(3))
                .andExpect(jsonPath("$.content[1].id").value(firstTieId))
                .andExpect(jsonPath("$.content[1].memberCount").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(4));

        mockMvc.perform(authenticated(get("/clubs")
                        .param("sort", "memberCount,desc")
                        .param("size", "2")
                        .param("page", "1"), reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(secondTieId))
                .andExpect(jsonPath("$.content[0].memberCount").value(1))
                .andExpect(jsonPath("$.content[1].id").value(emptyId))
                .andExpect(jsonPath("$.content[1].memberCount").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(4));
    }

    @Test
    void searchClubs_returnsOnlyActiveTitleMatches() throws Exception {
        var firstCreator = saveUser("search-first@example.com", "Search", "First");
        var secondCreator = saveUser("search-second@example.com", "Search", "Second");
        var reader = saveUser("search-reader@example.com", "Search", "Reader");
        createClub(firstCreator, "Debate Lounge", "Discuss technology", ClubVisibility.PUBLIC);
        createClub(secondCreator, "Cooking Circle", "Debate-free recipes", ClubVisibility.PRIVATE);
        var deletedClubId = createClub(firstCreator, "Deleted Debate", "Archived", ClubVisibility.PUBLIC);

        mockMvc.perform(authenticated(delete("/clubs/{clubId}", deletedClubId), firstCreator))
                .andExpect(status().isNoContent());

        mockMvc.perform(authenticated(get("/clubs/search")
                        .param("query", "debate")
                        .param("size", "1"), reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Debate Lounge"))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.page.totalPages").value(1));
    }

    @Test
    void searchClubs_memberCountSortKeepsTitleFilter() throws Exception {
        var firstCreator = saveUser("popular-search-first@example.com", "Search", "First");
        var secondCreator = saveUser("popular-search-second@example.com", "Search", "Second");
        var thirdCreator = saveUser("popular-search-third@example.com", "Search", "Third");
        var member = saveUser("popular-search-member@example.com", "Search", "Member");
        var reader = saveUser("popular-search-reader@example.com", "Search", "Reader");
        var firstId = createClub(firstCreator, "Debate Circle", "Description", ClubVisibility.PUBLIC);
        var secondId = createClub(secondCreator, "Debate Room", "Description", ClubVisibility.PUBLIC);
        var otherId = createClub(thirdCreator, "Cooking Circle", "Description", ClubVisibility.PUBLIC);

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", firstId), member))
                .andExpect(status().isOk());
        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", otherId), member))
                .andExpect(status().isOk());

        mockMvc.perform(authenticated(get("/clubs/search")
                        .param("query", "DEBATE")
                        .param("sort", "memberCount,desc"), reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(firstId))
                .andExpect(jsonPath("$.content[0].memberCount").value(2))
                .andExpect(jsonPath("$.content[1].id").value(secondId))
                .andExpect(jsonPath("$.content[1].memberCount").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(2));
    }

    @Test
    void memberCountSort_rejectsUnsupportedDirectionsAndEndpoints() throws Exception {
        var reader = saveUser("popular-invalid-reader@example.com", "Popular", "Reader");

        mockMvc.perform(authenticated(get("/clubs")
                        .param("sort", "memberCount,asc"), reader))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));

        mockMvc.perform(authenticated(get("/clubs/search")
                        .param("query", "debate")
                        .param("sort", "memberCount,desc")
                        .param("sort", "title,asc"), reader))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));

        mockMvc.perform(authenticated(get("/clubs/participated")
                        .param("userId", reader.getId().toString())
                        .param("sort", "memberCount,desc"), reader))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void participatedClubs_returnsOnlyAcceptedMembershipsAndActiveClubs() throws Exception {
        var firstCreator = saveUser("participated-first@example.com", "Participated", "First");
        var secondCreator = saveUser("participated-second@example.com", "Participated", "Second");
        var member = saveUser("participated-member@example.com", "Participated", "Member");
        var reader = saveUser("participated-reader@example.com", "Participated", "Reader");
        var acceptedClubId = createClub(firstCreator, "Accepted Club", "Description", ClubVisibility.PUBLIC);
        var requestedClubId = createClub(secondCreator, "Requested Club", "Description", ClubVisibility.PRIVATE);

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", acceptedClubId), member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", requestedClubId), member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("JOIN_REQUESTED"));

        mockMvc.perform(authenticated(get("/clubs/participated")
                        .param("userId", member.getId().toString())
                        .param("size", "20"), reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(acceptedClubId))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void participatedClubs_filtersByRoleAndPreservesUnfilteredResults() throws Exception {
        var user = saveUser("role-user@example.com", "Role", "User");
        var owner = saveUser("role-owner@example.com", "Role", "Owner");
        var reader = saveUser("role-reader@example.com", "Role", "Reader");
        var createdClubId = createClub(user, "Created Club", "Description", ClubVisibility.PUBLIC);
        var moderatedClubId = createClub(owner, "Moderated Club", "Description", ClubVisibility.PUBLIC);
        var joinedClubId = createClub(owner, "Joined Club", "Description", ClubVisibility.PUBLIC);
        var requestedClubId = createClub(owner, "Requested Club", "Description", ClubVisibility.PRIVATE);

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", moderatedClubId), user))
                .andExpect(status().isOk());
        mockMvc.perform(authenticated(post("/clubs/{clubId}/members/{userId}/moderator",
                        moderatedClubId, user.getId()), owner))
                .andExpect(status().isNoContent());
        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", joinedClubId), user))
                .andExpect(status().isOk());
        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", requestedClubId), user))
                .andExpect(status().isOk());

        mockMvc.perform(authenticated(get("/clubs/participated")
                        .param("userId", user.getId().toString()), reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder(
                        createdClubId, moderatedClubId, joinedClubId)))
                .andExpect(jsonPath("$.page.totalElements").value(3));

        mockMvc.perform(authenticated(get("/clubs/participated")
                        .param("userId", user.getId().toString())
                        .param("role", "CREATOR"), reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(createdClubId))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        mockMvc.perform(authenticated(get("/clubs/participated")
                        .param("userId", user.getId().toString())
                        .param("role", "MODERATOR"), reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(moderatedClubId))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        mockMvc.perform(authenticated(get("/clubs/participated")
                        .param("userId", user.getId().toString())
                        .param("role", "MEMBER"), reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(joinedClubId))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        mockMvc.perform(authenticated(get("/clubs/participated")
                        .param("userId", user.getId().toString())
                        .param("role", "UNKNOWN"), reader))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void updateAndDelete_areRestrictedToCreatorOrManager() throws Exception {
        var creator = saveUser("owner@example.com", "Club", "Owner");
        var outsider = saveUser("outsider@example.com", "Club", "Outsider");
        var clubId = createClub(creator, ClubVisibility.PUBLIC);
        var update = new ClubUpdateRequest("Updated Club", "Description", "Rules", ClubVisibility.PRIVATE);

        mockMvc.perform(authenticated(patch("/clubs/{clubId}", clubId), outsider)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(update)))
                .andExpect(status().isForbidden());

        mockMvc.perform(authenticated(patch("/clubs/{clubId}", clubId), creator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Club"))
                .andExpect(jsonPath("$.visibility").value("PRIVATE"));

        mockMvc.perform(authenticated(delete("/clubs/{clubId}", clubId), outsider))
                .andExpect(status().isForbidden());

        mockMvc.perform(authenticated(delete("/clubs/{clubId}", clubId), creator))
                .andExpect(status().isNoContent());

        mockMvc.perform(authenticated(get("/clubs/{clubId}", clubId), outsider))
                .andExpect(status().isNotFound());
    }

    @Test
    void join_publicAcceptsAndPrivateRequiresManagerApproval() throws Exception {
        var publicCreator = saveUser("public-creator@example.com", "Public", "Creator");
        var privateCreator = saveUser("private-creator@example.com", "Private", "Creator");
        var member = saveUser("join-member@example.com", "Join", "Member");
        var publicClubId = createClub(publicCreator, ClubVisibility.PUBLIC);
        var privateClubId = createClub(privateCreator, ClubVisibility.PRIVATE);

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", publicClubId), member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        var joinedEventCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ? AND payload_type LIKE '%ClubMemberJoinedEvent%'",
                Integer.class, String.valueOf(publicClubId));
        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", publicClubId), member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ? AND payload_type LIKE '%ClubMemberJoinedEvent%'",
                Integer.class, String.valueOf(publicClubId))).isEqualTo(joinedEventCount);

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", privateClubId), member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("JOIN_REQUESTED"));

        var requestEventCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ? AND payload_type LIKE '%ClubMemberJoinRequestedEvent%'",
                Integer.class, String.valueOf(privateClubId));

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", privateClubId), member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("JOIN_REQUESTED"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ? AND payload_type LIKE '%ClubMemberJoinRequestedEvent%'",
                Integer.class, String.valueOf(privateClubId))).isEqualTo(requestEventCount);

        mockMvc.perform(authenticated(post("/clubs/{clubId}/members/approve/{userId}", privateClubId, member.getId()), privateCreator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        assertThat(membershipRepository.findByClubIdAndUserId(privateClubId, member.getId()))
                .get()
                .extracting(membership -> membership.getStatus())
                .isEqualTo(ClubMembershipStatus.ACCEPTED);
    }

    @Test
    void inviteModeratorKickAndUnkick_followMembershipRules() throws Exception {
        var creator = saveUser("moderator-owner@example.com", "Moderator", "Owner");
        var target = saveUser("moderator-target@example.com", "Moderator", "Target");
        var clubId = createClub(creator, ClubVisibility.PUBLIC);

        mockMvc.perform(authenticated(post("/clubs/{clubId}/members/invite", clubId), creator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ClubMemberInviteRequest(target.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.status").value("INVITED"));

        mockMvc.perform(authenticated(post("/clubs/{clubId}/members/accept", clubId), target))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mockMvc.perform(authenticated(post("/clubs/{clubId}/members/{userId}/moderator", clubId, target.getId()), creator))
                .andExpect(status().isNoContent());

        mockMvc.perform(authenticated(delete("/clubs/{clubId}/members/{userId}/moderator", clubId, target.getId()), creator))
                .andExpect(status().isNoContent());

        mockMvc.perform(authenticated(post("/clubs/{clubId}/members/{userId}/kick", clubId, target.getId()), creator))
                .andExpect(status().isNoContent());

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", clubId), target))
                .andExpect(status().isConflict());

        mockMvc.perform(authenticated(post("/clubs/{clubId}/members/{userId}/unkick", clubId, target.getId()), creator))
                .andExpect(status().isNoContent());

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", clubId), target))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void invite_sameTargetConcurrently_keepsUniqueMembershipAndSingleEvent() throws Exception {
        var creator = saveUser("concurrent-invite-owner@example.com", "Concurrent", "Owner");
        var target = saveUser("concurrent-invite-target@example.com", "Concurrent", "Target");
        var clubId = createClub(creator, ClubVisibility.PUBLIC);
        var body = toJson(new ClubMemberInviteRequest(target.getId()));
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(authenticated(post("/clubs/{clubId}/members/invite", clubId), creator)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                        .andReturn().getResponse().getStatus();
            });
            var second = executor.submit(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(authenticated(post("/clubs/{clubId}/members/invite", clubId), creator)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                        .andReturn().getResponse().getStatus();
            });

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            int firstStatus = first.get(10, TimeUnit.SECONDS);
            int secondStatus = second.get(10, TimeUnit.SECONDS);
            assertThat(firstStatus).isIn(200, 409);
            assertThat(secondStatus).isIn(200, 409);
            assertThat(firstStatus == 200 || secondStatus == 200).isTrue();
        }

        assertThat(membershipRepository.findByClubIdAndUserId(clubId, target.getId()))
                .get()
                .extracting(membership -> membership.getStatus())
                .isEqualTo(ClubMembershipStatus.INVITED);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM club_memberships WHERE club_id = ? AND user_id = ?",
                Integer.class, clubId, target.getId())).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ? AND payload_type LIKE '%ClubMemberInvitedEvent%'",
                Integer.class, String.valueOf(clubId))).isEqualTo(1);
    }

    @Test
    void invitedMemberCanDeclineOwnInvitation() throws Exception {
        var creator = saveUser("decline-owner@example.com", "Decline", "Owner");
        var target = saveUser("decline-target@example.com", "Decline", "Target");
        var clubId = createClub(creator, ClubVisibility.PUBLIC);

        mockMvc.perform(authenticated(post("/clubs/{clubId}/members/invite", clubId), creator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ClubMemberInviteRequest(target.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVITED"));

        mockMvc.perform(authenticated(post("/clubs/{clubId}/members/decline", clubId), target))
                .andExpect(status().isOk());

        assertThat(membershipRepository.findByClubIdAndUserId(clubId, target.getId()))
                .get()
                .extracting(membership -> membership.getStatus())
                .isEqualTo(ClubMembershipStatus.DECLINED);
    }

    @Test
    void currentMembership_returnsCurrentRoleAndStatus() throws Exception {
        var creator = saveUser("context-creator@example.com", "Context", "Creator");
        var member = saveUser("context-member@example.com", "Context", "Member");
        var clubId = createClub(creator, ClubVisibility.PRIVATE);

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members/me", clubId), creator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CREATOR"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", clubId), member))
                .andExpect(status().isOk());

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members/me", clubId), member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.status").value("JOIN_REQUESTED"));

        mockMvc.perform(authenticated(post("/clubs/{clubId}/members/approve/{userId}", clubId, member.getId()), creator))
                .andExpect(status().isOk());
        mockMvc.perform(authenticated(post("/clubs/{clubId}/members/{userId}/moderator", clubId, member.getId()), creator))
                .andExpect(status().isNoContent());

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members/me", clubId), member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MODERATOR"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void currentMembership_withoutActiveMembership_returnsNoContent() throws Exception {
        var creator = saveUser("context-empty-creator@example.com", "Context", "Creator");
        var reader = saveUser("context-empty-reader@example.com", "Context", "Reader");
        var clubId = createClub(creator, ClubVisibility.PUBLIC);

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members/me", clubId), reader))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        mockMvc.perform(get("/clubs/{clubId}/members/me", clubId))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", clubId), reader))
                .andExpect(status().isOk());
        var membership = membershipRepository.findByClubIdAndUserId(clubId, reader.getId()).orElseThrow();
        membership.setDeleted(true);
        membershipRepository.save(membership);

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members/me", clubId), reader))
                .andExpect(status().isNoContent());
    }

    @Test
    void searchInviteCandidates_excludesMembershipsAndBlocksInEitherDirection() throws Exception {
        var creator = saveUser("invite-search-creator@example.com", "Club", "Creator");
        var moderator = saveUser("invite-search-moderator@example.com", "Club", "Moderator");
        var unjoined = saveUser("invite-search-unjoined@example.com", "Invite", "Candidate");
        var left = saveUser("invite-search-left@example.com", "Invite", "Candidate");
        var requested = saveUser("invite-search-requested@example.com", "Invite", "Candidate");
        var invited = saveUser("invite-search-invited@example.com", "Invite", "Candidate");
        var accepted = saveUser("invite-search-accepted@example.com", "Invite", "Candidate");
        var declined = saveUser("invite-search-declined@example.com", "Invite", "Candidate");
        var kicked = saveUser("invite-search-kicked@example.com", "Invite", "Candidate");
        var blockedByCreator = saveUser("invite-search-blocked-by-creator@example.com", "Invite", "Candidate");
        var blocksCreator = saveUser("invite-search-blocks-creator@example.com", "Invite", "Candidate");
        var blockedByModerator = saveUser("invite-search-blocked-by-moderator@example.com", "Invite", "Candidate");
        var blocksModerator = saveUser("invite-search-blocks-moderator@example.com", "Invite", "Candidate");
        var clubId = createClub(creator, ClubVisibility.PUBLIC);
        var club = clubRepository.findById(clubId).orElseThrow();

        saveMembership(club, moderator, ClubMembershipStatus.ACCEPTED, ClubMembershipRole.MODERATOR);
        saveMembership(club, left, ClubMembershipStatus.LEFT);
        saveMembership(club, requested, ClubMembershipStatus.JOIN_REQUESTED);
        saveMembership(club, invited, ClubMembershipStatus.INVITED);
        saveMembership(club, accepted, ClubMembershipStatus.ACCEPTED);
        saveMembership(club, declined, ClubMembershipStatus.DECLINED);
        saveMembership(club, kicked, ClubMembershipStatus.KICKED);
        saveBlock(creator, blockedByCreator);
        saveBlock(blocksCreator, creator);
        saveBlock(moderator, blockedByModerator);
        saveBlock(blocksModerator, moderator);

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members/invite-search", clubId)
                        .param("query", "Invite"), moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[*].userId", containsInAnyOrder(unjoined.getId(), left.getId())))
                .andExpect(jsonPath("$.page.totalElements").value(2));

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members/invite-search", clubId)
                        .param("query", "Invite"), unjoined))
                .andExpect(status().isForbidden());
    }

    @Test
    void currentMembership_missingOrDeletedClub_returnsClubNotFound() throws Exception {
        var creator = saveUser("context-deleted-creator@example.com", "Context", "Creator");
        var clubId = createClub(creator, ClubVisibility.PUBLIC);

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members/me", 9999), creator))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLUB_NOT_FOUND"));

        mockMvc.perform(authenticated(delete("/clubs/{clubId}", clubId), creator))
                .andExpect(status().isNoContent());

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members/me", clubId), creator))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLUB_NOT_FOUND"));
    }

    @Test
    void members_areVisibleToAllAuthenticatedUsersAndCanFilterByStatus() throws Exception {
        var creator = saveUser("members-owner@example.com", "Members", "Owner");
        var member = saveUser("members-user@example.com", "Members", "User");
        var regularMember = saveUser("members-regular@example.com", "Members", "Regular");
        var outsider = saveUser("members-outsider@example.com", "Members", "Outsider");
        var clubId = createClub(creator, ClubVisibility.PUBLIC);

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", clubId), member))
                .andExpect(status().isOk());
        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", clubId), regularMember))
                .andExpect(status().isOk());
        mockMvc.perform(authenticated(post("/clubs/{clubId}/members/{userId}/moderator",
                        clubId, member.getId()), creator))
                .andExpect(status().isNoContent());

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members", clubId)
                        .param("status", "ACCEPTED"), creator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].status").value("ACCEPTED"))
                .andExpect(jsonPath("$.content[*].userName",
                        containsInAnyOrder("members-owner", "members-user", "members-regular")));

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members", clubId)
                        .param("status", "ACCEPTED")
                        .param("role", "CREATOR"), creator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].userName").value("members-owner"))
                .andExpect(jsonPath("$.content[0].role").value("CREATOR"));

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members", clubId)
                        .param("status", "ACCEPTED")
                        .param("role", "CREATOR", "MODERATOR")
                        .param("size", "1"), creator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(2));

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members", clubId)
                        .param("role", "CREATOR,MODERATOR"), creator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].role", containsInAnyOrder("CREATOR", "MODERATOR")))
                .andExpect(jsonPath("$.page.totalElements").value(2));

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members", clubId), outsider))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3));
    }

    @Test
    void members_doNotReturnSoftDeletedUsers() throws Exception {
        var creator = saveUser("members-deleted-owner@example.com", "Members", "Owner");
        var member = saveUser("members-deleted-user@example.com", "Members", "Deleted");
        var clubId = createClub(creator, ClubVisibility.PUBLIC);

        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", clubId), member))
                .andExpect(status().isOk());

        mockMvc.perform(authenticated(post("/user/me/deactivate"), member))
                .andExpect(status().isNoContent());

        mockMvc.perform(authenticated(get("/clubs/{clubId}/members", clubId), creator)
                        .param("status", "ACCEPTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].userId").value(creator.getId()));
    }

    @Test
    void permanentUserDeletion_cascadesMembershipsButKeepsClub() throws Exception {
        var creator = saveUser("delete-owner@example.com", "Delete", "Owner");
        var member = saveUser("delete-member@example.com", "Delete", "Member");
        var clubId = createClub(creator, ClubVisibility.PUBLIC);
        mockMvc.perform(authenticated(post("/clubs/{clubId}/join", clubId), member))
                .andExpect(status().isOk());

        mockMvc.perform(authenticated(delete("/user/me"), creator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new DeleteAccountRequest("Password123!"))))
                .andExpect(status().isNoContent());

        assertThat(userRepository.findById(creator.getId())).isEmpty();
        assertThat(clubRepository.findById(clubId)).isPresent();
        assertThat(membershipRepository.findByClubIdAndUserId(clubId, creator.getId())).isEmpty();
        assertThat(membershipRepository.findByClubIdAndUserId(clubId, member.getId())).isPresent();
    }

    @Test
    void create_invalidRequestIsRejectedAndClubReadsRequireAuthentication() throws Exception {
        var user = saveUser("validation@example.com", "Validation", "User");
        var request = new ClubCreateRequest("", null, null, null);

        mockMvc.perform(authenticated(post("/clubs"), user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.validationErrors").isMap());

        mockMvc.perform(get("/clubs"))
                .andExpect(status().isUnauthorized());
    }

    private int createClub(com.founder.userservice.entity.user.User creator,
                           ClubVisibility visibility) throws Exception {
        return createClub(creator, "Club " + creator.getId(), "Description", visibility);
    }

    private int createClub(com.founder.userservice.entity.user.User creator,
                           String title,
                           String description,
                           ClubVisibility visibility) throws Exception {
        var request = new ClubCreateRequest(title, description, "Rules", visibility);
        var result = mockMvc.perform(authenticated(post("/clubs"), creator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(1))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
    }

    private void saveMembership(Club club, User user, ClubMembershipStatus status) {
        saveMembership(club, user, status, ClubMembershipRole.MEMBER);
    }

    private void saveMembership(Club club, User user, ClubMembershipStatus status,
                                ClubMembershipRole role) {
        membershipRepository.save(ClubMembership.builder()
                .club(club)
                .user(user)
                .role(role)
                .status(status)
                .build());
    }

    private void saveBlock(User blocker, User blocked) {
        blockRelationRepository.save(BlockRelation.builder()
                .blockerUser(blocker)
                .blockedUser(blocked)
                .build());
    }

    private MockHttpServletRequestBuilder authenticated(MockHttpServletRequestBuilder request,
                                                        com.founder.userservice.entity.user.User user) {
        return request
                .header("X-Gateway-Secret", "test-gateway-secret")
                .header("X-User-Id", user.getId().toString())
                .header("X-User-Email", user.getEmail())
                .header("X-User-Roles", "USER");
    }
}
