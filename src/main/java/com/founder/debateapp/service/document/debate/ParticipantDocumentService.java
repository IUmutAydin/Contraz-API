package com.founder.debateapp.service.document.debate;

import com.founder.debateapp.document.debate.embed.EventItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateParticipantMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.founder.debateapp.exception.error.debate.NotParticipantException;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ParticipantDocumentService {

    private final DebateParticipantMongoRepository repository;
    private final DocumentMapper documentMapper;

    public void addParticipant(Integer debateId, ParticipantItem item) {
        repository.addParticipant(debateId, item);
    }

    public void updateParticipantStatus(Integer debateId, Integer participantId, String status) {
        repository.updateParticipantStatus(debateId, participantId, status);
    }

    public void updateParticipantRole(Integer debateId, Integer participantId, String role) {
        repository.updateParticipantRole(debateId, participantId, role);
    }

    public void updateParticipantSide(Integer debateId, Integer participantId, String side) {
        repository.updateParticipantSide(debateId, participantId, side);
    }

    public void addEvent(Integer debateId, EventItem eventItem) {
        repository.addEvent(debateId, eventItem);
    }

    public List<ParticipantItem> getParticipants(Integer debateId) {
        return repository.findParticipantsList(debateId);
    }

    public Page<ParticipantResponse> getParticipantsPaginated(Integer debateId, Pageable pageable) {
        return getParticipantsPaginated(debateId, null, pageable);
    }

    public Page<ParticipantResponse> getParticipantsPaginated(Integer debateId, String status, Pageable pageable) {
        return repository.findParticipants(debateId, status, pageable)
                .map(documentMapper::toParticipantResponse);
    }

    public Optional<ParticipantItem> findActiveParticipant(Integer debateId, Integer userId) {
        return repository.findActiveParticipant(debateId, userId);
    }

    public ParticipantItem requireAcceptedParticipant(Integer debateId, Integer userId) {
        return repository.findActiveParticipant(debateId, userId)
                .orElseThrow(NotParticipantException::new);
    }

    public long countAcceptedParticipants(Integer debateId) {
        return repository.countAcceptedParticipants(debateId);
    }

    public boolean isParticipant(Integer debateId, Integer userId) {
        return repository.isParticipant(debateId, userId);
    }

    public boolean isInvited(Integer debateId, Integer userId) {
        return repository.isInvited(debateId, userId);
    }
}
