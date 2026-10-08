package com.founder.debateservice.unit.service;

import com.founder.debateservice.config.RedisProperties;
import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.entity.debate.MvpVoteResult;
import com.founder.debateservice.mapper.vote.MvpVoteMapper;
import com.founder.debateservice.service.redis.DebateMvpVoteCacheService;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DebateMvpVoteCacheServiceTest {

    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private RedisProperties redisProperties;
    @Mock private RedisScript<Long> mvpVoteDeltaScript;
    @Mock private UserProfileCacheService userProfileCacheService;
    @Mock private MvpVoteMapper mvpVoteMapper;
    @Mock private HashOperations<String, Object, Object> hashOperations;

    @InjectMocks private DebateMvpVoteCacheService service;

    @BeforeEach
    void setUp() {
        when(redisProperties.getDebateTtlSeconds()).thenReturn(7200L);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
    }

    @Test
    void incrementVote_shouldExecuteDeltaScript() {
        service.incrementVote(1, 20);

        verify(redisTemplate).execute(eq(mvpVoteDeltaScript), eq(List.of("debate:mvp-votes:1")),
                eq("20"), eq("1"), eq("7200"));
    }

    @Test
    void decrementVote_shouldExecuteDeltaScript() {
        service.decrementVote(1, 20);

        verify(redisTemplate).execute(eq(mvpVoteDeltaScript), eq(List.of("debate:mvp-votes:1")),
                eq("20"), eq("-1"), eq("7200"));
    }

    @Test
    void getCachedMvpVotes_shouldSortByCountAndCandidateIdAndLoadProfilesInBatch() {
        var raw = new LinkedHashMap<Object, Object>();
        raw.put("10", 2L);
        raw.put("30", 5L);
        raw.put("20", 5L);
        when(hashOperations.entries("debate:mvp-votes:1")).thenReturn(raw);

        var profile20 = profile(20, "twenty");
        var profile30 = profile(30, "thirty");
        var profile10 = profile(10, "ten");
        when(userProfileCacheService.getOrLoadBatch(eq(Set.of(30, 20, 10))))
                .thenReturn(Map.of(20, profile20, 30, profile30, 10, profile10));

        var result30 = MvpVoteResult.builder().userId(30).voteCount(5).build();
        var result20 = MvpVoteResult.builder().userId(20).voteCount(5).build();
        var result10 = MvpVoteResult.builder().userId(10).voteCount(2).build();
        when(mvpVoteMapper.toResult(30, 5L, profile30)).thenReturn(result30);
        when(mvpVoteMapper.toResult(20, 5L, profile20)).thenReturn(result20);
        when(mvpVoteMapper.toResult(10, 2L, profile10)).thenReturn(result10);

        var result = service.getCachedMvpVotes(1);

        assertThat(result).containsExactly(result20, result30, result10);
        verify(userProfileCacheService).getOrLoadBatch(eq(Set.of(30, 20, 10)));
    }

    @Test
    void getCachedMvpVotes_emptyHash_shouldReturnNull() {
        when(hashOperations.entries("debate:mvp-votes:1")).thenReturn(Map.of());

        var result = service.getCachedMvpVotes(1);

        assertThat(result).isNull();
        verify(userProfileCacheService, never()).getOrLoadBatch(anySet());
    }

    @Test
    void getCachedMvpVotes_missingProfiles_shouldMapResultsWithoutProfileData() {
        var raw = Map.<Object, Object>of("20", "2");
        var result20 = MvpVoteResult.builder().userId(20).voteCount(2).build();
        when(hashOperations.entries("debate:mvp-votes:1")).thenReturn(raw);
        when(userProfileCacheService.getOrLoadBatch(eq(Set.of(20)))).thenReturn(Map.of());
        when(mvpVoteMapper.toResult(eq(20), eq(2L), isNull())).thenReturn(result20);

        var result = service.getCachedMvpVotes(1);

        assertThat(result).containsExactly(result20);
        verify(userProfileCacheService).getOrLoadBatch(eq(Set.of(20)));
        verify(mvpVoteMapper).toResult(20, 2L, null);
    }

    @Test
    void invalidateMvpVotes_shouldDeleteDebateKey() {
        service.invalidateMvpVotes(1);

        verify(redisTemplate).delete("debate:mvp-votes:1");
    }

    private CachedUserProfileDocument profile(Integer userId, String username) {
        return CachedUserProfileDocument.builder().userId(userId).username(username).build();
    }
}
