package com.founder.userservice.kafka;

import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.user.UserProfile;
import com.founder.userservice.kafka.event.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventProducer {

    private static final String TOPIC = "user.events";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void publishUserCreated(User user) {
        UserCreatedEvent event = new UserCreatedEvent(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getUserNameField()
        );
        kafkaTemplate.send(TOPIC, user.getId().toString(), event);
        log.info("Published UserCreatedEvent for userId={}", user.getId());
    }

    public void publishUserUpdated(User user) {
        UserUpdatedEvent event = new UserUpdatedEvent(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getUserNameField()
        );
        kafkaTemplate.send(TOPIC, user.getId().toString(), event);
        log.info("Published UserUpdatedEvent for userId={}", user.getId());
    }

    public void publishProfileUpdated(UserProfile profile) {
        ProfileUpdatedEvent event = new ProfileUpdatedEvent(
                profile.getUser().getId(),
                profile.getBio(),
                profile.getEducation(),
                profile.getProfilePictureUrl(),
                profile.getLocation()
        );
        kafkaTemplate.send(TOPIC, profile.getUser().getId().toString(), event);
        log.info("Published ProfileUpdatedEvent for userId={}", profile.getUser().getId());
    }

    public void publishUserSoftDeleted(Integer userId) {
        UserSoftDeletedEvent event = new UserSoftDeletedEvent(userId);
        kafkaTemplate.send(TOPIC, userId.toString(), event);
        log.info("Published UserSoftDeletedEvent for userId={}", userId);
    }

    public void publishUserDeleted(Integer userId) {
        UserDeletedEvent event = new UserDeletedEvent(userId);
        kafkaTemplate.send(TOPIC, userId.toString(), event);
        log.info("Published UserDeletedEvent for userId={}", userId);
    }
}
