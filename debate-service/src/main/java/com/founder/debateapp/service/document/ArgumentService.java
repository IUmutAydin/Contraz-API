package com.founder.debateapp.service.document;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.embed.ArgumentItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateActionMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ArgumentService {

    private final DebateActionMongoRepository repository;
    private final DocumentMapper documentMapper;
    private final DebateDocumentHelper helper;

    public ArgumentResponse addArgument(Integer debateId, Integer userId, ArgumentCreateRequest request) {
        helper.requireLive(debateId);
        var participant = helper.requireSideParticipant(debateId, userId);
        var userEmbed = helper.resolveUserEmbed(userId);

        var doc = findOrCreate(debateId);
        var arg = ArgumentItem.builder()
                .argumentId(UUID.randomUUID().toString())
                .participantId(participant.getParticipantId())
                .user(userEmbed)
                .side(participant.getSide())
                .content(request.content())
                .createdAt(Instant.now())
                .build();
        doc.getArguments().add(arg);
        repository.save(doc);
        return documentMapper.toArgumentResponse(arg);
    }

    public ArgumentResponse updateArgument(Integer debateId, String argumentId, Integer userId, ArgumentUpdateRequest request) {
        helper.requireLive(debateId);
        helper.requireSideParticipant(debateId, userId);

        var arg = repository.findArgumentById(debateId, argumentId)
                .orElseThrow(ArgumentNotFoundException::new);
        if (!arg.getUser().getUserId().equals(userId)) {
            throw new NotOwnerException();
        }

        repository.updateArgumentContent(debateId, argumentId, request.content(), Instant.now());
        return repository.findArgumentById(debateId, argumentId)
                .map(documentMapper::toArgumentResponse)
                .orElseThrow(ArgumentNotFoundException::new);
    }

    public void deleteArgument(Integer debateId, String argumentId, Integer userId) {
        helper.requireLive(debateId);
        helper.requireSideParticipant(debateId, userId);
        var arg = repository.findArgumentById(debateId, argumentId)
                .orElseThrow(ArgumentNotFoundException::new);
        if (!arg.getUser().getUserId().equals(userId)) {
            throw new NotOwnerException();
        }
        repository.softDeleteArgument(debateId, argumentId);
    }

    public ArgumentPageResponse getArguments(Integer debateId, Integer userId, String cursor, String direction, int limit) {
        helper.requireAcceptedForRead(debateId, userId);
        int capped = Math.min(Math.max(limit, 1), 100);
        int fetchLimit = capped + 1;

        Map<String, Map<String, Integer>> allCounts = repository.findReactionCountsGroupedByArgument(debateId);

        if (cursor == null) {
            var arguments = repository.findRecentArguments(debateId, fetchLimit);
            boolean hasOlder = arguments.size() > capped;
            if (hasOlder) arguments = arguments.subList(0, capped);
            return documentMapper.toArgumentPageResponse(
                    arguments.stream().map(a -> documentMapper.toArgumentResponse(a, allCounts.getOrDefault(a.getArgumentId(), Map.of()))).toList(),
                    hasOlder,
                    false
            );
        }

        var cursorArg = repository.findArgumentById(debateId, cursor)
                .orElseThrow(ArgumentNotFoundException::new);
        var cursorCreatedAt = cursorArg.getCreatedAt();

        if ("AFTER".equalsIgnoreCase(direction)) {
            var arguments = repository.findArgumentsAfter(debateId, cursorCreatedAt, fetchLimit);
            boolean hasNewer = arguments.size() > capped;
            if (hasNewer) arguments = arguments.subList(0, capped);
            return documentMapper.toArgumentPageResponse(
                    arguments.stream().map(a -> documentMapper.toArgumentResponse(a, allCounts.getOrDefault(a.getArgumentId(), Map.of()))).toList(),
                    false,
                    hasNewer
            );
        }

        var arguments = repository.findArgumentsBefore(debateId, cursorCreatedAt, fetchLimit);
        boolean hasOlder = arguments.size() > capped;
        if (hasOlder) arguments = arguments.subList(0, capped);
        return documentMapper.toArgumentPageResponse(
                arguments.stream().map(a -> documentMapper.toArgumentResponse(a, allCounts.getOrDefault(a.getArgumentId(), Map.of()))).toList(),
                hasOlder,
                false
        );
    }

    private DebateActionDocument findOrCreate(Integer debateId) {
        return repository.findByDebateId(debateId)
                .orElseGet(() -> repository.save(DebateActionDocument.builder()
                        .session(SessionEmbed.builder().debateId(debateId).build())
                        .build()));
    }
}
