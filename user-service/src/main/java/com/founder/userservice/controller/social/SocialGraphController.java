package com.founder.userservice.controller.social;

import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.social.SocialGraphService;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import io.swagger.v3.oas.annotations.Operation;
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
@Tag(name = "Social Graph", description = "Follow and block relationship operations")
public class SocialGraphController {

    private final SocialGraphService socialGraphService;

    @PostMapping("/users/{id}/follow")
    @Operation(summary = "Follow a user", description = "Creates a one-way follow relationship with the target user.")
    public ResponseEntity<Void> follow(@PathVariable Integer id, @AuthenticationPrincipal UserPrincipal currentUser) {
        socialGraphService.follow(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/users/{id}/follow")
    @Operation(summary = "Unfollow a user", description = "Removes the follow relationship with the target user. Repeating the operation is idempotent.")
    public ResponseEntity<Void> unfollow(@PathVariable Integer id, @AuthenticationPrincipal UserPrincipal currentUser) {
        socialGraphService.unfollow(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/user/me/following")
    @Operation(summary = "List followed users", description = "Returns the authenticated user's following list with pagination.")
    public ResponseEntity<Page<UserSearchResponse>> following(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(socialGraphService.getFollowing(currentUser.id(), pageable));
    }

    @GetMapping("/user/me/followers")
    @Operation(summary = "List followers", description = "Returns the authenticated user's follower list with pagination.")
    public ResponseEntity<Page<UserSearchResponse>> followers(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(socialGraphService.getFollowers(currentUser.id(), pageable));
    }

    @DeleteMapping("/users/{id}/followers")
    @Operation(summary = "Remove a follower", description = "Removes the target user from the authenticated user's followers.")
    public ResponseEntity<Void> removeFollower(@PathVariable Integer id,
                                                @AuthenticationPrincipal UserPrincipal currentUser) {
        socialGraphService.removeFollower(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/users/{id}/block")
    @Operation(summary = "Block a user", description = "Blocks the target user and removes existing follow relationships in both directions.")
    public ResponseEntity<Void> block(@PathVariable Integer id, @AuthenticationPrincipal UserPrincipal currentUser) {
        socialGraphService.block(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/users/{id}/block")
    @Operation(summary = "Unblock a user", description = "Removes the block relationship with the target user. Repeating the operation is idempotent.")
    public ResponseEntity<Void> unblock(@PathVariable Integer id, @AuthenticationPrincipal UserPrincipal currentUser) {
        socialGraphService.unblock(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/user/me/blocked")
    @Operation(summary = "List blocked users", description = "Returns the authenticated user's blocked-user list with pagination.")
    public ResponseEntity<Page<UserSearchResponse>> blocked(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(socialGraphService.getBlockedUsers(currentUser.id(), pageable));
    }
}
