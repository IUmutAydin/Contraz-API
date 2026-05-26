package com.founder.fileservice.controller;

import com.founder.fileservice.dto.request.FileUploadRequest;
import com.founder.fileservice.dto.request.ProfilePictureUploadRequest;
import com.founder.fileservice.dto.response.FileResponse;
import com.founder.fileservice.dto.response.ProfilePictureResponse;
import com.founder.fileservice.security.UserPrincipal;
import com.founder.fileservice.service.FileService;
import com.founder.fileservice.service.ProfilePictureService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/files")
@RequiredArgsConstructor
@Tag(name = "Files")
public class FileController {

    private final FileService fileService;
    private final ProfilePictureService profilePictureService;

    @PostMapping("/debates")
    public ResponseEntity<FileResponse> uploadDebateFile(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestBody @Valid FileUploadRequest request) {
        FileResponse response = fileService.requestDebateFileUploadUrl(
                request.debateId(), currentUser.id(),
                request.fileName(), request.contentType(), request.sizeBytes());
        return ResponseEntity.created(URI.create("/files/" + response.id())).body(response);
    }

    @PostMapping("/profile-pictures")
    public ResponseEntity<ProfilePictureResponse> uploadProfilePicture(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestBody @Valid ProfilePictureUploadRequest request) {
        ProfilePictureResponse response = profilePictureService.requestUploadUrl(
                currentUser.id(), request.fileName(), request.contentType(), request.sizeBytes());
        return ResponseEntity.created(URI.create("/files/" + response.id())).body(response);
    }

    @PostMapping("/profile-pictures/{fileId}/confirm")
    public ResponseEntity<ProfilePictureResponse> confirmProfilePicture(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer fileId) {
        return ResponseEntity.ok(profilePictureService.confirmProfilePicture(fileId, currentUser.id()));
    }

    @DeleteMapping("/profile-pictures/{fileId}")
    public ResponseEntity<Void> deleteProfilePicture(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer fileId) {
        profilePictureService.delete(fileId, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/debates/{fileId}")
    public ResponseEntity<Void> deleteDebateFile(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer fileId) {
        fileService.delete(fileId, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/debates/debate/{debateId}")
    public ResponseEntity<List<FileResponse>> listDebateFiles(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer debateId) {
        return ResponseEntity.ok(fileService.listDebateFiles(debateId, currentUser.id()));
    }

    @PostMapping("/debates/{fileId}/confirm")
    public ResponseEntity<FileResponse> confirmDebateFile(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer fileId) {
        return ResponseEntity.ok(fileService.confirmDebateFile(fileId, currentUser.id()));
    }
}
