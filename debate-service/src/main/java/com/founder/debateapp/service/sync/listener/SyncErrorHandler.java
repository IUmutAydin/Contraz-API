package com.founder.debateapp.service.sync.listener;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class SyncErrorHandler {

    public void handle(String operation, Runnable action) {
        try {
            action.run();
        } catch (Exception e) {
            log.error("Failed to sync {}", operation, e);
        }
    }
}