package com.founder.debateapp.unit.service;

import com.founder.debateapp.exception.error.debate.DebateAccessDeniedException;
import com.founder.debateapp.exception.error.participant.UserCannotBeInvitedException;
import com.founder.debateapp.repository.mongo.SocialRelationMongoRepository;
import com.founder.debateapp.service.access.DebateBlockAccessGuard;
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
                .isInstanceOf(DebateAccessDeniedException.class);
    }

    @Test
    void ensureAllowed_blockDoesNotExist_shouldAllowAccess() {
        when(socialRelationRepository.existsBlockBetween(42, 99)).thenReturn(false);

        guard.ensureAllowed(42, 99);

        verify(socialRelationRepository).existsBlockBetween(42, 99);
    }

    @Test
    void ensureInviteAllowed_blockExists_shouldThrowUserCannotBeInvited() {
        when(socialRelationRepository.existsBlockBetween(42, 99)).thenReturn(true);

        assertThatThrownBy(() -> guard.ensureInviteAllowed(42, 99))
                .isInstanceOf(UserCannotBeInvitedException.class)
                .hasMessage("User cannot be invited to this debate");
    }
}
