package com.founder.debateservice.integration.service;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.document.redis.CachedPresenceDocument;
import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.repository.redis.LiveDebateRedisRepository;
import com.founder.debateservice.repository.redis.PresenceRedisRepository;
import com.founder.debateservice.repository.redis.UserProfileRedisRepository;
import com.founder.debateservice.service.redis.PresenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class PresenceServiceRedisIT extends BaseIT {

    @Autowired
    private PresenceService presenceService;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private PresenceRedisRepository presenceRedisRepository;

    @Autowired
    private LiveDebateRedisRepository liveDebateRedisRepository;

    @Autowired
    private UserProfileRedisRepository userProfileRedisRepository;

    @BeforeEach
    void cleanRedis() {
        presenceRedisRepository.deleteAll();
        liveDebateRedisRepository.deleteAll();
        userProfileRedisRepository.deleteAll();
    }

    @Test
    void getOnlineUsers_ReturnsEnrichedData_WhenUsersOnline() {
        presenceRedisRepository.save(CachedPresenceDocument.builder()
                .userId(1).status("ONLINE").lastSeen(Instant.now()).currentDebate(100).build());
        presenceRedisRepository.save(CachedPresenceDocument.builder()
                .userId(2).status("ONLINE").lastSeen(Instant.now()).currentDebate(101).build());

        userProfileRedisRepository.save(CachedUserProfileDocument.builder()
                .userId(1).firstName("John").lastName("Doe").username("johndoe").build());
        userProfileRedisRepository.save(CachedUserProfileDocument.builder()
                .userId(2).firstName("Jane").lastName("Smith").username("janesmith").build());

        liveDebateRedisRepository.save(LiveDebateDocument.builder()
                .id(100).title("Debate One").status("LIVE").build());
        liveDebateRedisRepository.save(LiveDebateDocument.builder()
                .id(101).title("Debate Two").status("LIVE").build());

        var result = presenceService.getOnlineUsers();

        assertThat(result).hasSize(2);
        var user1 = result.stream().filter(u -> u.userId().equals(1)).findFirst().orElseThrow();
        assertThat(user1.firstName()).isEqualTo("John");
        assertThat(user1.lastName()).isEqualTo("Doe");
        assertThat(user1.userName()).isEqualTo("johndoe");
        assertThat(user1.debateId()).isEqualTo(100);
        assertThat(user1.debateTitle()).isEqualTo("Debate One");

        var user2 = result.stream().filter(u -> u.userId().equals(2)).findFirst().orElseThrow();
        assertThat(user2.firstName()).isEqualTo("Jane");
        assertThat(user2.lastName()).isEqualTo("Smith");
        assertThat(user2.userName()).isEqualTo("janesmith");
        assertThat(user2.debateId()).isEqualTo(101);
        assertThat(user2.debateTitle()).isEqualTo("Debate Two");
    }

    @Test
    void getOnlineUsers_ReturnsEmpty_WhenNoOnlineUsers() {
        var result = presenceService.getOnlineUsers();

        assertThat(result).isEmpty();
    }

    @Test
    void getOnlineUsers_ProfileNotFound_FieldsAreNull() {
        presenceRedisRepository.save(CachedPresenceDocument.builder()
                .userId(1).status("ONLINE").lastSeen(Instant.now()).currentDebate(100).build());

        var result = presenceService.getOnlineUsers();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).userId()).isEqualTo(1);
        assertThat(result.get(0).firstName()).isNull();
        assertThat(result.get(0).lastName()).isNull();
        assertThat(result.get(0).userName()).isNull();
        assertThat(result.get(0).profilePictureId()).isNull();
    }

    @Test
    void getOnlineUsers_NoCurrentDebate_DebateFieldsNull() {
        presenceRedisRepository.save(CachedPresenceDocument.builder()
                .userId(1).status("ONLINE").lastSeen(Instant.now()).currentDebate(null).build());
        userProfileRedisRepository.save(CachedUserProfileDocument.builder()
                .userId(1).firstName("John").lastName("Doe").username("johndoe").build());

        var result = presenceService.getOnlineUsers();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).userId()).isEqualTo(1);
        assertThat(result.get(0).firstName()).isEqualTo("John");
        assertThat(result.get(0).lastName()).isEqualTo("Doe");
        assertThat(result.get(0).debateId()).isNull();
        assertThat(result.get(0).debateTitle()).isNull();
    }

    @Test
    void setOnline_DoesNotExpirePresenceDocument() {
        presenceService.setOnline(777, 100, "session-777");

        var key = CachedPresenceDocument.class.getName() + ":777";
        var ttl = redisTemplate.getExpire(key, TimeUnit.SECONDS);

        assertThat(ttl).isEqualTo(-1L);
    }
}
