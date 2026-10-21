package com.founder.debateservice.service.document;

import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateParticipantMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ParticipantDocumentService {

    private final DebateParticipantMongoRepository repository;
    private final DocumentMapper documentMapper;
    private final DebateDocumentHelper helper;

    public void addParticipant(Integer debateId, ParticipantItem item) {
        repository.addParticipant(debateId, item);
    }

    public void updateParticipantStatus(Integer debateId, Integer participantId, String status) {
        repository.updateParticipantStatus(debateId, participantId, status);
    }

    public void updateParticipantStatusAndRole(Integer debateId, Integer participantId, String status, String role) {
        repository.updateParticipantStatusAndRole(debateId, participantId, status, role);
    }

    public void updateParticipantRole(Integer debateId, Integer participantId, String role) {
        repository.updateParticipantRole(debateId, participantId, role);
    }

    public void updateParticipantSide(Integer debateId, Integer participantId, String side) {
        repository.updateParticipantSide(debateId, participantId, side);
    }

    public Page<ParticipantResponse> getParticipantsPaginated(Integer debateId, ParticipantStatus status,
                                                                List<ParticipantRole> roles, ParticipantSide side,
                                                                Pageable pageable) {
        return repository.findParticipants(debateId, status, roles, side, pageable)
                .map(documentMapper::toParticipantResponse);
    }

    public long countAcceptedParticipants(Integer debateId) {
        return repository.countAcceptedParticipants(debateId);
    }

    public Map<Integer, Integer> countAcceptedParticipantsBatch(List<Integer> debateIds) {
        return repository.countAcceptedParticipantsBatch(debateIds);
    }

    public long countAcceptedSideParticipants(Integer debateId) {
        return repository.countAcceptedSideParticipants(debateId);
    }

    public Map<Integer, Integer> countAcceptedSideParticipantsBatch(List<Integer> debateIds) {
        return repository.countAcceptedSideParticipantsBatch(debateIds);
    }

    public List<Integer> findDebateIdsByParticipantUserId(Integer userId) {
        return repository.findDebateIdsByParticipantUserId(userId);
    }
}
