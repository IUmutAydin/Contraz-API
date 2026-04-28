package com.founder.debateapp.service.core.debate;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.dto.response.debate.DebateResponse;
import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.Tag;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.outbox.OutboxEvent;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.TagRepository;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.founder.debateapp.service.sync.event.DebateCreatedEvent;
import com.founder.debateapp.service.sync.event.DebateUpdatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DebateService {

    private final DebateRepository debateRepository;
    private final TagRepository tagRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final DebateMapper debateMapper;

    @Transactional
    public DebateResponse create(DebateCreateRequest request, User currentUser) {
        var debate = debateMapper.toEntity(request);
        debate.setCreator(currentUser);
        debate.setSlug(generateSlug(request.title()));

        if (request.tags() != null && !request.tags().isEmpty()) {
            debate.setTags(resolveTags(request.tags()));
        }

        debateRepository.save(debate);

        var payload = new DebateCreatedEvent(
                debate.getId(), debate.getTitle(), debate.getSlug(), debate.getTopic(),
                currentUser.getId(), debate.getStatus().name(), debate.getFormat().name(),
                debate.getVisibility().name(), debate.getLanguage(), debate.getMaxParticipants()
        );
        saveOutbox(AggregateType.DEBATE, String.valueOf(debate.getId()), EventType.DEBATE_CREATED, payload);
        eventPublisher.publishEvent(payload);

        return debateMapper.toResponse(debate);
    }

    public DebateResponse getById(Integer id) {
        return debateMapper.toResponse(findById(id));
    }

    @Transactional
    public DebateResponse update(Integer id, DebateUpdateRequest request) {
        var debate = findById(id);
        debateMapper.updateFromRequest(request, debate);

        if (request.tags() != null) {
            debate.setTags(resolveTags(request.tags()));
        }

        if (request.title() != null) {
            debate.setSlug(generateSlug(request.title()));
        }

        debateRepository.save(debate);

        var payload = new DebateUpdatedEvent(
                debate.getId(), debate.getTitle(), debate.getSlug(), debate.getTopic(),
                debate.getStatus().name(), debate.getFormat().name(), debate.getVisibility().name()
        );
        saveOutbox(AggregateType.DEBATE, String.valueOf(debate.getId()), EventType.DEBATE_UPDATED, payload);
        eventPublisher.publishEvent(payload);

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public void delete(Integer id) {
        var debate = findById(id);
        debate.setDeleted(true);
        debateRepository.save(debate);
    }

    private Debate findById(Integer id) {
        return debateRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("Debate not found"));
    }

    private Set<Tag> resolveTags(java.util.List<String> tagNames) {
        Set<Tag> tags = new HashSet<>();
        for (String name : tagNames) {
            var slug = generateSlug(name);
            var tag = tagRepository.findBySlug(slug)
                    .orElseGet(() -> tagRepository.save(Tag.builder()
                            .name(name)
                            .slug(slug)
                            .usageCount(0)
                            .build()));
            tags.add(tag);
        }
        return tags;
    }

    private String generateSlug(String input) {
        return Normalizer.normalize(input.toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("[\\p{InCombiningDiacriticalMarks}]", "")
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-");
    }

    private void saveOutbox(AggregateType aggregateType, String aggregateId,
                            EventType eventType, Object payload) {
        outboxEventRepository.save(OutboxEvent.builder()
                .aggregateType(aggregateType)
                .aggregateId(aggregateId)
                .eventType(eventType)
                .payload(payload)
                .processed(false)
                .build());
    }
}
