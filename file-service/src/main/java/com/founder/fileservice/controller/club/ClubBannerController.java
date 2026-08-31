package com.founder.fileservice.controller.club;

import com.founder.fileservice.dto.request.club.ClubBannerUploadRequest;
import com.founder.fileservice.dto.response.club.ClubBannerConfirmResponse;
import com.founder.fileservice.dto.response.club.ClubBannerUploadResponse;
import com.founder.fileservice.security.UserPrincipal;
import com.founder.fileservice.service.club.ClubBannerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/files")
@RequiredArgsConstructor
public class ClubBannerController {

    private final ClubBannerService clubBannerService;

    @PostMapping("/clubs/{clubId}/banner")
    public ResponseEntity<ClubBannerUploadResponse> uploadClubBanner(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer clubId,
            @RequestBody @Valid ClubBannerUploadRequest request) {
        var response = clubBannerService.requestUploadUrl(clubId, currentUser.id(), request);
        return ResponseEntity.created(URI.create("/files/clubs/" + clubId + "/banner/" + response.id()))
                .body(response);
    }

    @PostMapping("/clubs/{clubId}/banner/{fileId}/confirm")
    public ResponseEntity<ClubBannerConfirmResponse> confirmClubBanner(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer clubId,
            @PathVariable Integer fileId) {
        return ResponseEntity.ok(clubBannerService.confirm(clubId, fileId, currentUser.id()));
    }

    @DeleteMapping("/clubs/{clubId}/banner")
    public ResponseEntity<Void> deleteClubBanner(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer clubId) {
        clubBannerService.deleteBanner(clubId, currentUser.id());
        return ResponseEntity.noContent().build();
    }
}
