package com.founder.fileservice.service.club;

import com.founder.fileservice.dto.request.club.ClubBannerUploadRequest;
import com.founder.fileservice.dto.response.club.ClubBannerConfirmResponse;
import com.founder.fileservice.dto.response.club.ClubBannerUploadResponse;
import com.founder.fileservice.entity.club.ClubBannerMetadata;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.event.club.ClubBannerDeletedEvent;
import com.founder.fileservice.event.club.ClubBannerUploadedEvent;
import com.founder.fileservice.exception.error.file.FileException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;
import com.founder.fileservice.service.FilePersistenceHelper;
import com.founder.fileservice.service.FileValidator;
import com.founder.fileservice.service.S3Service;
import com.founder.fileservice.properties.S3Properties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.time.Instant;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class ClubBannerService {

    private final FilePersistenceHelper persistenceHelper;
    private final ClubAccessService clubAccessService;
    private final S3Service s3Service;
    private final FileValidator fileValidator;
    private final S3Properties s3Properties;

    public ClubBannerUploadResponse requestUploadUrl(Integer clubId, Integer userId,
                                                     ClubBannerUploadRequest request) {
        clubAccessService.requireManager(clubId, userId);
        fileValidator.preValidate(request.fileName(), request.contentType(), request.sizeBytes());
        String objectKey = "clubs/" + clubId + "/banner";
        ClubBannerMetadata metadata = persistenceHelper.saveNewClubBannerMetadata(
                clubId, userId, request.fileName(), objectKey, request.contentType(), request.sizeBytes());
        String uploadUrl = s3Service.generatePresignedUploadUrl(
                metadata.getObjectKey(), request.contentType(), request.sizeBytes());
        log.info("Presigned club banner upload URL generated: fileId={}, clubId={}, userId={}",
                metadata.getId(), clubId, userId);
        return ClubBannerUploadResponse.builder()
                .id(metadata.getId())
                .uploadUrl(uploadUrl)
                .cacheControl(s3Properties.upload().cacheControl())
                .build();
    }

    public ClubBannerConfirmResponse confirm(Integer clubId, Integer fileId, Integer userId) {
        ClubBannerMetadata metadata = persistenceHelper.findClubBanner(fileId);
        if (!Objects.equals(metadata.getClubId(), clubId)
                || !Objects.equals(metadata.getUploadedByUserId(), userId)) {
            throw new FileException(BusinessErrorCodes.FILE_ACCESS_FORBIDDEN);
        }
        clubAccessService.requireManager(clubId, userId);
        if (metadata.getStatus() == FileStatus.COMPLETED) {
            return response(metadata);
        }
        if (metadata.getStatus() != FileStatus.PENDING) {
            throw new FileException(BusinessErrorCodes.FILE_STATE_INVALID);
        }
        try {
            s3Service.headObject(metadata.getObjectKey());
        } catch (NoSuchKeyException e) {
            log.warn("Club banner not found in S3: fileId={}, clubId={}, objectKey={}",
                    fileId, clubId, metadata.getObjectKey());
            throw new FileException(BusinessErrorCodes.FILE_NOT_FOUND);
        }
        Instant updatedAt = Instant.now();
        String bannerUrl = s3Service.generateDownloadUrl(metadata.getObjectKey(), updatedAt);
        boolean published = persistenceHelper.confirmClubBannerAndPublish(
                fileId, new ClubBannerUploadedEvent(clubId, bannerUrl), updatedAt);
        if (published) {
            log.info("Club banner confirmed: fileId={}, clubId={}", fileId, clubId);
        }
        return ClubBannerConfirmResponse.builder().bannerUrl(bannerUrl).build();
    }

    public void deleteBanner(Integer clubId, Integer userId) {
        clubAccessService.requireManager(clubId, userId);
        deleteBanner(clubId);
    }

    public void deleteBanner(Integer clubId) {
        var metadata = persistenceHelper.findActiveClubBanner(clubId);
        if (metadata.isEmpty()) {
            return;
        }

        ClubBannerMetadata current = metadata.get();
        s3Service.deleteFile(current.getObjectKey());
        persistenceHelper.deleteClubBannerAndPublish(current.getId(),
                new ClubBannerDeletedEvent(clubId));
        log.info("Club banner deleted: fileId={}, clubId={}", current.getId(), clubId);
    }

    private ClubBannerConfirmResponse response(ClubBannerMetadata metadata) {
        return ClubBannerConfirmResponse.builder()
                .bannerUrl(s3Service.generateDownloadUrl(metadata.getObjectKey(), metadata.getUpdatedAt()))
                .build();
    }
}
