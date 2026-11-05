package com.founder.debateservice.service.document;

import com.founder.debateservice.document.debate.DebateArgumentDocument;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateservice.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateservice.dto.response.debate.ArgumentPageResponse;
import com.founder.debateservice.dto.response.debate.ArgumentResponse;
import com.founder.debateservice.exception.error.argument.ArgumentException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateArgumentMongoRepository;
import com.founder.debateservice.service.redis.DebateLiveCacheService;
import com.founder.debateservice.service.redis.ReactionCacheService;
import com.founder.debateservice.service.document.ReactionService;
import com.founder.debateservice.websocket.publisher.WsPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ArgumentService {

    private final DebateArgumentMongoRepository argumentRepository;
    private final DocumentMapper documentMapper;
    private final DebateDocumentHelper helper;
    private final DebateLiveCacheService liveCacheService;
    private final ReactionCacheService reactionCacheService;
    private final ReactionService reactionService;
    private final WsPublisher wsPublisher;

    public ArgumentResponse addArgument(Integer debateId, Integer userId, ArgumentCreateRequest request) {
        var participant = helper.ensureLiveSideParticipant(debateId, userId);
        var reply = resolveNewReply(debateId, request.replyTo());
        var userEmbed = helper.resolveUserEmbed(userId);

        var arg = DebateArgumentDocument.builder()
                .argumentId(UUID.randomUUID().toString())
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participantId(participant.getParticipantId())
                .user(userEmbed)
                .side(participant.getSide())
                .content(request.content())
                .replyTo(request.replyTo())
                .createdAt(Instant.now())
                .build();
        argumentRepository.save(arg);
        var response = toResponse(arg, reply, Map.of(), null);
        wsPublisher.publishToDebate(debateId, "ARGUMENT_ADDED", response);
        return response;
    }

    public ArgumentResponse updateArgument(Integer debateId, String argumentId, Integer userId, ArgumentUpdateRequest request) {
        helper.ensureLiveSideParticipant(debateId, userId);

        var arg = argumentRepository.findByArgumentId(debateId, argumentId)
                .orElseThrow(() -> new ArgumentException(BusinessErrorCodes.ARGUMENT_NOT_FOUND));
        if (arg.isDeleted()) {
            throw new ArgumentException(BusinessErrorCodes.ARGUMENT_NOT_FOUND);
        }
        if (!arg.getUser().getUserId().equals(userId)) {
            throw new ArgumentException(BusinessErrorCodes.CONTENT_OWNER_REQUIRED);
        }

        argumentRepository.updateArgumentContent(debateId, argumentId, request.content(), Instant.now());
        var response = argumentRepository.findByArgumentId(debateId, argumentId)
                .map(updated -> toResponse(debateId, updated, Map.of(), null))
                .orElseThrow(() -> new ArgumentException(BusinessErrorCodes.ARGUMENT_NOT_FOUND));
        wsPublisher.publishToDebate(debateId, "ARGUMENT_UPDATED", response);
        return response;
    }

    public void deleteArgument(Integer debateId, String argumentId, Integer userId) {
        helper.ensureLiveSideParticipant(debateId, userId);
        var arg = argumentRepository.findByArgumentId(debateId, argumentId)
                .orElseThrow(() -> new ArgumentException(BusinessErrorCodes.ARGUMENT_NOT_FOUND));
        if (!arg.getUser().getUserId().equals(userId)) {
            throw new ArgumentException(BusinessErrorCodes.CONTENT_OWNER_REQUIRED);
        }
        argumentRepository.softDeleteArgument(debateId, argumentId);
        wsPublisher.publishToDebate(debateId, "ARGUMENT_DELETED",
                Map.of("argumentId", argumentId));
    }

    public void deleteByAdmin(Integer debateId, String argumentId) {
        var arg = argumentRepository.findByArgumentId(debateId, argumentId)
                .orElseThrow(() -> new ArgumentException(BusinessErrorCodes.ARGUMENT_NOT_FOUND));
        if (arg.isDeleted()) {
            return;
        }

        argumentRepository.softDeleteArgument(debateId, argumentId);
    }

    public void restoreArgument(Integer debateId, String argumentId) {
        var arg = argumentRepository.findByArgumentId(debateId, argumentId)
                .orElseThrow(() -> new ArgumentException(BusinessErrorCodes.ARGUMENT_NOT_FOUND));
        if (!arg.isDeleted()) {
            return;
        }

        argumentRepository.restoreArgument(debateId, argumentId);
    }

    public DebateArgumentDocument findByArgumentIdOrThrow(Integer debateId, String argumentId) {
        return argumentRepository.findByArgumentId(debateId, argumentId)
                .orElseThrow(() -> new ArgumentException(BusinessErrorCodes.ARGUMENT_NOT_FOUND));
    }

    public ArgumentPageResponse getArguments(Integer debateId, Integer userId, String cursor, String direction, int limit) {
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
            var cursorArg = findByArgumentIdOrThrow(debateId, cursor);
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
        Map<String, Map<String, Integer>> counts;
        Map<String, String> myReactions;
        if (liveCacheService.isDebateCached(debateId)) {
            counts = reactionCacheService.getGroupedCounts(debateId, argIds);
            myReactions = reactionCacheService.getMyReactions(debateId, argIds, userId);
        } else {
            counts = reactionService.findReactionCountsByArgumentIds(debateId, argIds);
            myReactions = reactionService.findMyReactionTypesByArgumentIds(debateId, argIds, userId);
        }

        return documentMapper.toArgumentPageResponse(
                toResponses(debateId, arguments, counts, myReactions),
                hasOlder,
                hasNewer
        );
    }

    private DebateArgumentDocument resolveNewReply(Integer debateId, String replyTo) {
        if (replyTo == null) return null;
        var reply = argumentRepository.findByArgumentId(debateId, replyTo)
                .orElseThrow(() -> new ArgumentException(BusinessErrorCodes.ARGUMENT_NOT_FOUND));
        if (reply.isDeleted()) {
            throw new ArgumentException(BusinessErrorCodes.ARGUMENT_NOT_FOUND);
        }
        return reply;
    }

    private ArgumentResponse toResponse(Integer debateId,
                                        DebateArgumentDocument argument,
                                        Map<String, Integer> reactionCounts,
                                        String myReaction) {
        if (argument.getReplyTo() == null) {
            return documentMapper.toArgumentResponse(argument, reactionCounts, myReaction);
        }
        var reply = argumentRepository.findByArgumentId(debateId, argument.getReplyTo()).orElse(null);
        return toResponse(argument, reply, reactionCounts, myReaction);
    }

    private ArgumentResponse toResponse(DebateArgumentDocument argument,
                                        DebateArgumentDocument reply,
                                        Map<String, Integer> reactionCounts,
                                        String myReaction) {
        if (argument.getReplyTo() == null) {
            return documentMapper.toArgumentResponse(argument, reactionCounts, myReaction);
        }
        var preview = reply == null
                ? documentMapper.toDeletedReplyPreview(argument.getReplyTo())
                : documentMapper.toArgumentReplyPreview(reply);
        return documentMapper.toArgumentResponse(argument, preview, reactionCounts, myReaction);
    }

    private List<ArgumentResponse> toResponses(
            Integer debateId,
            List<DebateArgumentDocument> arguments,
            Map<String, Map<String, Integer>> counts,
            Map<String, String> myReactions) {
        var replyIds = new LinkedHashSet<String>();
        for (var argument : arguments) {
            if (argument.getReplyTo() != null) {
                replyIds.add(argument.getReplyTo());
            }
        }

        var repliesById = new HashMap<String, DebateArgumentDocument>();
        for (var reply : argumentRepository.findByArgumentIds(debateId, replyIds)) {
            repliesById.put(reply.getArgumentId(), reply);
        }

        var responses = new ArrayList<ArgumentResponse>(arguments.size());
        for (var argument : arguments) {
            responses.add(toResponse(
                    argument,
                    repliesById.get(argument.getReplyTo()),
                    counts.getOrDefault(argument.getArgumentId(), Map.of()),
                    myReactions.get(argument.getArgumentId())));
        }
        return responses;
    }
}
