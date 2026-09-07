package com.founder.userservice.controller.social;

import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.social.SocialGraphService;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Tag(name = "Social Graph")
public class SocialGraphController {

    private final SocialGraphService socialGraphService;
    @PostMapping("/users/{id}/follow")
    @Operation(summary = "Follow a user")
    public ResponseEntity<Void> follow(
            @Parameter(description = "User identifier", required = true) @PathVariable Integer id,
            @AuthenticationPrincipal UserPrincipal currentUser) {
        socialGraphService.follow(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/users/{id}/follow")
    @Operation(summary = "Unfollow a user")
    public ResponseEntity<Void> unfollow(
            @Parameter(description = "User identifier", required = true) @PathVariable Integer id,
            @AuthenticationPrincipal UserPrincipal currentUser) {
        socialGraphService.unfollow(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
    @GetMapping("/user/me/following")
    @Operation(summary = "List followed users")
    public ResponseEntity<Page<UserSearchResponse>> following(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(socialGraphService.getFollowing(currentUser.id(), pageable));
    }
    @GetMapping("/user/me/followers")
    @Operation(summary = "List followers")
    public ResponseEntity<Page<UserSearchResponse>> followers(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(socialGraphService.getFollowers(currentUser.id(), pageable));
    }
    @DeleteMapping("/users/{id}/followers")
    @Operation(summary = "Remove a follower")
    public ResponseEntity<Void> removeFollower(
                                                @Parameter(description = "Follower user identifier", required = true) @PathVariable Integer id,
                                                @AuthenticationPrincipal UserPrincipal currentUser) {
        socialGraphService.removeFollower(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
    @PostMapping("/users/{id}/block")
    @Operation(summary = "Block a user")
    public ResponseEntity<Void> block(
            @Parameter(description = "User identifier", required = true) @PathVariable Integer id,
            @AuthenticationPrincipal UserPrincipal currentUser) {
        socialGraphService.block(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/users/{id}/block")
    @Operation(summary = "Unblock a user")
    public ResponseEntity<Void> unblock(
            @Parameter(description = "User identifier", required = true) @PathVariable Integer id,
            @AuthenticationPrincipal UserPrincipal currentUser) {
        socialGraphService.unblock(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
    @GetMapping("/user/me/blocked")
    @Operation(summary = "List blocked users")
    public ResponseEntity<Page<UserSearchResponse>> blocked(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(socialGraphService.getBlockedUsers(currentUser.id(), pageable));
    }
}
