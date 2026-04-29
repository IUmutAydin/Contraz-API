package com.founder.debateapp.service.core.debate;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.dto.response.debate.DebateResponse;
import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.Tag;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.TagRepository;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import lombok.RequiredArgsConstructor;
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
    private final OutboxHelper outboxHelper;
    private final DebateMapper debateMapper;
    private final EventMapper eventMapper;

    @Transactional
    public DebateResponse create(DebateCreateRequest request, User currentUser) {
        var debate = debateMapper.toEntity(request);
        debate.setCreator(currentUser);
        debate.setSlug(generateSlug(request.title()));

        if (request.tags() != null && !request.tags().isEmpty()) {
            debate.setTags(resolveTags(request.tags()));
        }

        debateRepository.save(debate);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_CREATED,
                eventMapper.toDebateCreatedEvent(debate));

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

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_UPDATED,
                eventMapper.toDebateUpdatedEvent(debate));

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
}
