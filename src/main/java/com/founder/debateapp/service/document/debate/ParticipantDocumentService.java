package com.founder.debateapp.service.document.debate;

import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.embed.EventItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateParticipantMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ParticipantDocumentService {

    private final DebateParticipantMongoRepository repository;
    private final DocumentMapper documentMapper;

    public DebateParticipantDocument findOrCreate(Integer debateId) {
        return repository.findByDebateId(debateId)
                .orElseGet(() -> repository.save(DebateParticipantDocument.builder()
                        .session(SessionEmbed.builder().debateId(debateId).build())
                        .build()));
    }

    public void addParticipant(Integer debateId, ParticipantItem item) {
        var doc = findOrCreate(debateId);
        doc.getParticipants().removeIf(p -> p.getParticipantId().equals(item.getParticipantId()));
        doc.getParticipants().add(item);
        repository.save(doc);
    }

    public void updateParticipantStatus(Integer debateId, Integer participantId, String status) {
        repository.findByDebateId(debateId).ifPresent(doc -> {
            doc.getParticipants().stream()
                    .filter(p -> p.getParticipantId().equals(participantId))
                    .findFirst()
                    .ifPresent(p -> {
                        p.setStatus(status);
                        repository.save(doc);
                    });
        });
    }

    public void addEvent(Integer debateId, EventItem eventItem) {
        var doc = findOrCreate(debateId);
        doc.getEvents().add(eventItem);
        repository.save(doc);
    }

    public List<ParticipantItem> getParticipants(Integer debateId) {
        return repository.findByDebateId(debateId)
                .map(DebateParticipantDocument::getParticipants)
                .orElse(List.of());
    }

    public Page<ParticipantResponse> getParticipantsPaginated(Integer debateId, org.springframework.data.domain.Pageable pageable) {
        return repository.findParticipants(debateId, pageable)
                .map(documentMapper::toParticipantResponse);
    }

    public Optional<ParticipantItem> findActiveParticipant(Integer debateId, Integer userId) {
        return repository.findActiveParticipant(debateId, userId);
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
