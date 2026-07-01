package com.founder.debateapp.controller.debate;

import com.founder.debateapp.properties.LiveKitProperties;
import com.founder.debateapp.service.livekit.LiveKitWebhookService;
import io.livekit.server.WebhookReceiver;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/voice")
@RequiredArgsConstructor
@Hidden
public class VoiceWebhookController {

    private final LiveKitProperties properties;
    private final LiveKitWebhookService webhookService;

    @PostMapping("/webhook")
    public ResponseEntity<String> handleWebhook(
            HttpServletRequest request,
            @RequestBody String body) {

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(401).body("Missing or invalid Authorization header");
        }

        WebhookReceiver receiver = new WebhookReceiver(properties.getApiKey(), properties.getApiSecret());
        try {
            var event = receiver.receive(body, authHeader);
            webhookService.handle(event);
            return ResponseEntity.ok("OK");
        } catch (Exception e) {
            log.error("Webhook verification failed", e);
            return ResponseEntity.status(401).body("Webhook verification failed");
        }
    }
}
