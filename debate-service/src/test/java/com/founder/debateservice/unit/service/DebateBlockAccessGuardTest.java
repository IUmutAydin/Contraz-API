package com.founder.debateservice.unit.service;

import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.repository.mongo.SocialRelationMongoRepository;
import com.founder.debateservice.service.access.DebateBlockAccessGuard;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebateBlockAccessGuardTest {

    @Mock
    private SocialRelationMongoRepository socialRelationRepository;

    @InjectMocks
    private DebateBlockAccessGuard guard;

    @Test
    void ensureAllowed_blockExists_shouldThrowAccessDenied() {
        when(socialRelationRepository.existsBlockBetween(42, 99)).thenReturn(true);

        assertThatThrownBy(() -> guard.ensureAllowed(42, 99))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void ensureAllowed_blockDoesNotExist_shouldAllowAccess() {
        when(socialRelationRepository.existsBlockBetween(42, 99)).thenReturn(false);

        guard.ensureAllowed(42, 99);

        verify(socialRelationRepository).existsBlockBetween(42, 99);
    }

    @Test
    void ensureInviteAllowed_blockExists_shouldThrowInvitationNotAllowed() {
        when(socialRelationRepository.existsBlockBetween(42, 99)).thenReturn(true);

        assertThatThrownBy(() -> guard.ensureInviteAllowed(42, 99))
                .isInstanceOf(ParticipantException.class)
                .hasMessage("User cannot be invited to this debate");
    }
}
