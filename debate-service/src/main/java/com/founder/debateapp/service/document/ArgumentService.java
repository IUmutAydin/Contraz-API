package com.founder.debateapp.service.document;

import com.founder.debateapp.document.debate.DebateArgumentDocument;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.exception.error.debate.ArgumentNotFoundException;
import com.founder.debateapp.exception.error.debate.NotOwnerException;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateArgumentMongoRepository;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.ReactionCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ArgumentService {

    private final DebateArgumentMongoRepository argumentRepository;
    private final ReactionService reactionService;
    private final ReactionCacheService reactionCacheService;
    private final DebateCacheService debateCacheService;
    private final DocumentMapper documentMapper;
    private final DebateDocumentHelper helper;

    public ArgumentResponse addArgument(Integer debateId, Integer userId, ArgumentCreateRequest request) {
        helper.requireLive(debateId);
        var participant = helper.requireSideParticipant(debateId, userId);
        var userEmbed = helper.resolveUserEmbed(userId);

        var arg = DebateArgumentDocument.builder()
                .argumentId(UUID.randomUUID().toString())
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participantId(participant.getParticipantId())
                .user(userEmbed)
                .side(participant.getSide())
                .content(request.content())
                .createdAt(Instant.now())
                .build();
        argumentRepository.save(arg);
        return documentMapper.toArgumentResponse(arg);
    }

    public ArgumentResponse updateArgument(Integer debateId, String argumentId, Integer userId, ArgumentUpdateRequest request) {
        helper.requireLive(debateId);
        helper.requireSideParticipant(debateId, userId);

        var arg = argumentRepository.findByArgumentId(debateId, argumentId)
                .orElseThrow(ArgumentNotFoundException::new);
        if (!arg.getUser().getUserId().equals(userId)) {
            throw new NotOwnerException();
        }

        argumentRepository.updateArgumentContent(debateId, argumentId, request.content(), Instant.now());
        return argumentRepository.findByArgumentId(debateId, argumentId)
                .map(documentMapper::toArgumentResponse)
                .orElseThrow(ArgumentNotFoundException::new);
    }

    public void deleteArgument(Integer debateId, String argumentId, Integer userId) {
        helper.requireLive(debateId);
        helper.requireSideParticipant(debateId, userId);
        var arg = argumentRepository.findByArgumentId(debateId, argumentId)
                .orElseThrow(ArgumentNotFoundException::new);
        if (!arg.getUser().getUserId().equals(userId)) {
            throw new NotOwnerException();
        }
        argumentRepository.softDeleteArgument(debateId, argumentId);
    }

    public ArgumentPageResponse getArguments(Integer debateId, Integer userId, String cursor, String direction, int limit) {
        helper.requireAcceptedForRead(debateId, userId);
        int capped = Math.min(Math.max(limit, 1), 100);
        int fetchLimit = capped + 1;

        List<DebateArgumentDocument> arguments;
        boolean hasOlder = false;
        boolean hasNewer = false;

        if (cursor == null) {
            arguments = argumentRepository.findRecentArguments(debateId, fetchLimit);
            hasOlder = arguments.size() > capped;
            if (hasOlder) arguments = arguments.subList(0, capped);
        } else {
            var cursorArg = argumentRepository.findByArgumentId(debateId, cursor)
                    .orElseThrow(ArgumentNotFoundException::new);
            var cursorCreatedAt = cursorArg.getCreatedAt();

            if ("AFTER".equalsIgnoreCase(direction)) {
                arguments = argumentRepository.findArgumentsAfter(debateId, cursorCreatedAt, fetchLimit);
                hasNewer = arguments.size() > capped;
                if (hasNewer) arguments = arguments.subList(0, capped);
            } else {
                arguments = argumentRepository.findArgumentsBefore(debateId, cursorCreatedAt, fetchLimit);
                hasOlder = arguments.size() > capped;
                if (hasOlder) arguments = arguments.subList(0, capped);
            }
        }

        var argIds = arguments.stream().map(DebateArgumentDocument::getArgumentId).toList();
        Map<String, Map<String, Integer>> counts = debateCacheService.isDebateCached(debateId)
                ? reactionCacheService.getGroupedCounts(debateId, argIds)
                : reactionService.findReactionCountsByArgumentIds(debateId, argIds);

        return documentMapper.toArgumentPageResponse(
                arguments.stream().map(a -> documentMapper.toArgumentResponse(a, counts.getOrDefault(a.getArgumentId(), Map.of()))).toList(),
                hasOlder,
                hasNewer
        );
    }
}
