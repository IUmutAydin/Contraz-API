// DebateDocumentHelper unit test — access control, participant validation, user embed resolution
package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.document.debate.embed.ClubEmbed;
import com.founder.debateservice.entity.club.ClubMembershipStatus;
import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateParticipantMongoRepository;
import com.founder.debateservice.repository.mongo.MongoUserProfileRepository;
import com.founder.debateservice.repository.club.ClubMembershipRepository;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.document.SessionService;
import com.founder.debateservice.service.access.DebateBlockAccessGuard;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebateDocumentHelperTest {

    @Mock
    private MongoUserProfileRepository userProfileRepository;

    @Mock
    private DebateParticipantMongoRepository participantRepository;

    @Mock
    private ClubMembershipRepository clubMembershipRepository;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private SessionService sessionService;

    @Mock
    private DebateBlockAccessGuard blockAccessGuard;

    @InjectMocks
    private DebateDocumentHelper helper;

    @Test
    void resolveUserEmbed_profileFound_shouldReturnMappedEmbed() {
        var profile = UserProfileDocument.builder()
                .userId(1)
                .firstName("John")
                .lastName("Doe")
                .userName("johndoe")
                .build();
        var embed = UserEmbed.builder()
                .userId(1)
                .firstName("John")
                .lastName("Doe")
                .userName("johndoe")
                .build();
        when(userProfileRepository.findByUserId(1)).thenReturn(Optional.of(profile));
        when(documentMapper.toUserEmbed(profile)).thenReturn(embed);

        var result = helper.resolveUserEmbed(1);

        assertThat(result).isEqualTo(embed);
        verify(documentMapper).toUserEmbed(profile);
    }

    @Test
    void resolveUserEmbed_profileNotFound_shouldReturnMinimalEmbed() {
        when(userProfileRepository.findByUserId(99)).thenReturn(Optional.empty());

        var result = helper.resolveUserEmbed(99);

        assertThat(result).isNotNull();
        assertThat(result.getUserId()).isEqualTo(99);
        assertThat(result.getFirstName()).isNull();
        assertThat(result.getLastName()).isNull();
        assertThat(result.getUserName()).isNull();
    }

    @Test
    void ensureAccepted_accepted_shouldReturnItem() {
        var participant = ParticipantItem.builder()
                .participantId(10)
                .user(UserEmbed.builder().userId(5).build())
                .status("ACCEPTED")
                .build();
        when(participantRepository.findActiveParticipant(1, 5)).thenReturn(Optional.of(participant));

        var result = helper.ensureAccepted(1, 5);

        assertThat(result).isEqualTo(participant);
        assertThat(result.getStatus()).isEqualTo("ACCEPTED");
    }

    @Test
    void ensureAccepted_notFound_shouldThrowNotParticipant() {
        when(participantRepository.findActiveParticipant(1, 99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> helper.ensureAccepted(1, 99))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void ensureAccepted_notAccepted_shouldThrowNotParticipant() {
        var participant = ParticipantItem.builder()
                .participantId(10)
                .user(UserEmbed.builder().userId(5).build())
                .status("KICKED")
                .build();
        when(participantRepository.findActiveParticipant(1, 5)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> helper.ensureAccepted(1, 5))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void ensureSideParticipant_forSide_shouldReturnItem() {
        var participant = ParticipantItem.builder()
                .participantId(10)
                .user(UserEmbed.builder().userId(5).build())
                .status("ACCEPTED")
                .side("FOR")
                .build();
        when(participantRepository.findActiveParticipant(1, 5)).thenReturn(Optional.of(participant));

        var result = helper.ensureSideParticipant(1, 5);

        assertThat(result).isEqualTo(participant);
    }

    @Test
    void ensureSideParticipant_againstSide_shouldReturnItem() {
        var participant = ParticipantItem.builder()
                .participantId(11)
                .user(UserEmbed.builder().userId(6).build())
                .status("ACCEPTED")
                .side("AGAINST")
                .build();
        when(participantRepository.findActiveParticipant(1, 6)).thenReturn(Optional.of(participant));

        var result = helper.ensureSideParticipant(1, 6);

        assertThat(result).isEqualTo(participant);
    }

    @Test
    void ensureSideParticipant_observer_shouldThrowObserverNotAllowed() {
        var participant = ParticipantItem.builder()
                .participantId(12)
                .user(UserEmbed.builder().userId(7).build())
                .status("ACCEPTED")
                .side("OBSERVER")
                .build();
        when(participantRepository.findActiveParticipant(1, 7)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> helper.ensureSideParticipant(1, 7))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void ensureReadAccess_public_shouldNotThrow() {
        var session = DebateSessionDocument.builder().debateId(1).visibility("PUBLIC").build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);

        helper.ensureReadAccess(1, 5);

        verify(sessionService).findByDebateIdOrThrow(1);
        verifyNoInteractions(participantRepository);
    }

    @Test
    void ensureReadAccess_clubAcceptedMember_shouldNotThrow() {
        var session = DebateSessionDocument.builder()
                .debateId(1)
                .visibility("CLUB")
                .club(ClubEmbed.builder().clubId(7).build())
                .build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        when(clubMembershipRepository.existsByClubIdAndUserIdAndStatus(
                7, 5, ClubMembershipStatus.ACCEPTED)).thenReturn(true);

        helper.ensureReadAccess(1, 5);

        verify(sessionService).findByDebateIdOrThrow(1);
        verifyNoInteractions(participantRepository);
    }

    @Test
    void ensureReadAccess_inviteOnly_participant_shouldNotThrow() {
        var session = DebateSessionDocument.builder().debateId(1).visibility("INVITE_ONLY").build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        when(participantRepository.isParticipant(1, 5)).thenReturn(true);

        helper.ensureReadAccess(1, 5);

        verify(participantRepository).isParticipant(1, 5);
    }

    @Test
    void ensureRoomReadAccess_inviteOnly_creatorAfterLeaving_shouldNotRequireAcceptedParticipant() {
        var session = DebateSessionDocument.builder()
                .debateId(1)
                .visibility("INVITE_ONLY")
                .creator(UserEmbed.builder().userId(5).build())
                .build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);

        helper.ensureRoomReadAccess(1, 5);

        verifyNoInteractions(participantRepository);
    }

    @Test
    void ensureReadAccess_inviteOnly_creatorAfterLeaving_shouldStillRequireAcceptedParticipant() {
        var session = DebateSessionDocument.builder()
                .debateId(1)
                .visibility("INVITE_ONLY")
                .creator(UserEmbed.builder().userId(5).build())
                .build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        when(participantRepository.isParticipant(1, 5)).thenReturn(false);

        assertThatThrownBy(() -> helper.ensureReadAccess(1, 5))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void ensureReadAccess_inviteOnly_notParticipant_shouldThrowAccessDenied() {
        var session = DebateSessionDocument.builder().debateId(1).visibility("INVITE_ONLY").build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        when(participantRepository.isParticipant(1, 99)).thenReturn(false);

        assertThatThrownBy(() -> helper.ensureReadAccess(1, 99))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void findForRead_public_shouldReturnDocument() {
        var session = DebateSessionDocument.builder().debateId(1).visibility("PUBLIC").build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);

        var result = helper.findForRead(1, 5);

        assertThat(result).isEqualTo(session);
        verify(sessionService).findByDebateIdOrThrow(1);
    }

    @Test
    void findForRead_inviteOnly_notParticipant_shouldThrowAccessDenied() {
        var session = DebateSessionDocument.builder().debateId(1).visibility("INVITE_ONLY").build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        when(participantRepository.isParticipant(1, 99)).thenReturn(false);

        assertThatThrownBy(() -> helper.findForRead(1, 99))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void findForRead_clubAcceptedMember_shouldReturnDocument() {
        var session = DebateSessionDocument.builder()
                .debateId(1)
                .visibility("CLUB")
                .club(ClubEmbed.builder().clubId(7).build())
                .build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        when(clubMembershipRepository.existsByClubIdAndUserIdAndStatus(
                7, 5, ClubMembershipStatus.ACCEPTED)).thenReturn(true);

        assertThat(helper.findForRead(1, 5)).isEqualTo(session);

        verify(participantRepository, never()).isParticipant(1, 5);
    }

    @Test
    void findForRead_clubParticipant_shouldReturnDocument() {
        var session = DebateSessionDocument.builder()
                .debateId(1)
                .visibility("CLUB")
                .club(ClubEmbed.builder().clubId(7).build())
                .build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        when(clubMembershipRepository.existsByClubIdAndUserIdAndStatus(
                7, 5, ClubMembershipStatus.ACCEPTED)).thenReturn(false);
        when(participantRepository.isParticipant(1, 5)).thenReturn(true);

        assertThat(helper.findForRead(1, 5)).isEqualTo(session);
    }

    @Test
    void findForRead_clubOutsider_shouldThrowAccessDenied() {
        var session = DebateSessionDocument.builder()
                .debateId(1)
                .visibility("CLUB")
                .club(ClubEmbed.builder().clubId(7).build())
                .build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        when(clubMembershipRepository.existsByClubIdAndUserIdAndStatus(
                7, 99, ClubMembershipStatus.ACCEPTED)).thenReturn(false);
        when(participantRepository.isParticipant(1, 99)).thenReturn(false);

        assertThatThrownBy(() -> helper.findForRead(1, 99))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void ensureLiveSideParticipant_liveAndSide_shouldReturnParticipant() {
        var session = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        var participant = ParticipantItem.builder()
                .participantId(10)
                .user(UserEmbed.builder().userId(5).build())
                .status("ACCEPTED")
                .side("FOR")
                .build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        when(participantRepository.findActiveParticipant(1, 5)).thenReturn(Optional.of(participant));

        var result = helper.ensureLiveSideParticipant(1, 5);

        assertThat(result).isEqualTo(participant);
        verify(sessionService).findByDebateIdOrThrow(1);
        verify(participantRepository).findActiveParticipant(1, 5);
    }

    @Test
    void ensureLiveSideParticipant_observer_shouldThrowObserverNotAllowed() {
        var session = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        var participant = ParticipantItem.builder()
                .participantId(12)
                .user(UserEmbed.builder().userId(7).build())
                .status("ACCEPTED")
                .side("OBSERVER")
                .build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        when(participantRepository.findActiveParticipant(1, 7)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> helper.ensureLiveSideParticipant(1, 7))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void ensureLiveSideParticipant_notLive_shouldThrowDebateNotLive() {
        var session = DebateSessionDocument.builder().debateId(1).status("COMPLETED").build();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);

        assertThatThrownBy(() -> helper.ensureLiveSideParticipant(1, 5))
                .isInstanceOf(DebateException.class);

        verify(participantRepository, never()).findActiveParticipant(anyInt(), anyInt());
    }
}
