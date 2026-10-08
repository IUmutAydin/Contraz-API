package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateParticipantMongoRepository;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.document.ParticipantDocumentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ParticipantDocumentServiceTest {

    @Mock private DebateParticipantMongoRepository repository;
    @Mock private DocumentMapper documentMapper;
    @Mock private DebateDocumentHelper helper;

    @InjectMocks private ParticipantDocumentService service;

    @Test
    void addParticipant_delegatesToRepository() {
        var item = ParticipantItem.builder().participantId(1).build();

        service.addParticipant(1, item);

        verify(repository).addParticipant(1, item);
    }

    @Test
    void updateParticipantStatus_delegatesToRepository() {
        service.updateParticipantStatus(1, 10, "ACCEPTED");

        verify(repository).updateParticipantStatus(1, 10, "ACCEPTED");
    }

    @Test
    void updateParticipantStatusAndRole_delegatesToRepository() {
        service.updateParticipantStatusAndRole(1, 10, "LEFT", "PARTICIPANT");

        verify(repository).updateParticipantStatusAndRole(1, 10, "LEFT", "PARTICIPANT");
    }

    @Test
    void updateParticipantRole_delegatesToRepository() {
        service.updateParticipantRole(1, 10, "MODERATOR");

        verify(repository).updateParticipantRole(1, 10, "MODERATOR");
    }

    @Test
    void updateParticipantSide_delegatesToRepository() {
        service.updateParticipantSide(1, 10, "FOR");

        verify(repository).updateParticipantSide(1, 10, "FOR");
    }

    @Test
    void getParticipantsPaginated_shouldDelegateToRepository() {
        var pageable = PageRequest.of(0, 10);
        var item = ParticipantItem.builder().participantId(1).build();
        var itemPage = new PageImpl<>(List.of(item), pageable, 1);
        var response = new ParticipantResponse(1, null, null, null, null);
        when(repository.findParticipants(1, null, null, null, pageable)).thenReturn(itemPage);
        when(documentMapper.toParticipantResponse(item)).thenReturn(response);

        var result = service.getParticipantsPaginated(1, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).id()).isEqualTo(1);
    }

    @Test
    void countAcceptedParticipants_delegatesToRepository() {
        when(repository.countAcceptedParticipants(1)).thenReturn(5L);

        var result = service.countAcceptedParticipants(1);

        assertThat(result).isEqualTo(5L);
        verify(repository).countAcceptedParticipants(1);
    }
}
