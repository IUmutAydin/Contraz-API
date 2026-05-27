package com.founder.fileservice.scheduler;

import com.founder.fileservice.service.FileCleanupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class FileCleanupScheduler {

    private final FileCleanupService fileCleanupService;

    @Scheduled(fixedDelayString = "${file.cleanup.pending-interval-ms:300000}")
    public void cleanupExpiredPendingFiles() {
        log.info("Starting cleanup of expired pending files");
        fileCleanupService.cleanupExpiredPendingFiles();
    }

    @Scheduled(fixedDelayString = "${file.cleanup.failed-interval-ms:600000}")
    public void cleanupFailedFiles() {
        log.info("Starting cleanup of failed files");
        fileCleanupService.cleanupFailedFiles();
    }
}
