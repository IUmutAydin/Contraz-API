package com.founder.debateapp.service.document.debate;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.embed.ArgumentItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateActionMongoRepository;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ArgumentService {

    private final DebateActionMongoRepository repository;
    private final SessionService sessionService;
    private final ParticipantDocumentService participantDocumentService;
    private final DocumentMapper documentMapper;
    private final MongoUserProfileRepository userProfileRepository;

    public ArgumentResponse addArgument(Integer debateId, Integer userId, ArgumentCreateRequest request) {
        var session = sessionService.findByDebateIdOrThrow(debateId);
        if (!"LIVE".equals(session.getStatus())) {
            throw new DebateNotLiveException();
        }
        var participant = participantDocumentService.requireAcceptedParticipant(debateId, userId);
        var profile = userProfileRepository.findByUserId(userId).orElse(null);
        var userEmbed = profile != null ? documentMapper.toUserEmbed(profile) : UserEmbed.builder().userId(userId).build();

        var doc = findOrCreate(debateId);
        var arg = ArgumentItem.builder()
                .argumentId(UUID.randomUUID().toString())
                .participantId(participant.getParticipantId())
                .user(userEmbed)
                .side(participant.getSide())
                .content(request.content())
                .mediaUrl(request.mediaUrl())
                .createdAt(Instant.now())
                .build();
        doc.getArguments().add(arg);
        repository.save(doc);
        return documentMapper.toArgumentResponse(arg);
    }

    public ArgumentResponse updateArgument(Integer debateId, String argumentId, Integer userId, ArgumentUpdateRequest request) {
        var session = sessionService.findByDebateIdOrThrow(debateId);
        if (!"LIVE".equals(session.getStatus())) {
            throw new DebateNotLiveException();
        }

        var arg = repository.findArgumentById(debateId, argumentId)
                .orElseThrow(ArgumentNotFoundException::new);
        if (!arg.getUser().getUserId().equals(userId)) {
            throw new NotOwnerException();
        }

        var doc = repository.findByDebateId(debateId)
                .orElseThrow(ArgumentNotFoundException::new);
        doc.getArguments().stream()
                .filter(a -> a.getArgumentId().equals(argumentId))
                .findFirst()
                .ifPresent(a -> {
                    a.setContent(request.content());
                    a.setMediaUrl(request.mediaUrl());
                    a.setUpdatedAt(Instant.now());
                });
        repository.save(doc);
        return repository.findArgumentById(debateId, argumentId)
                .map(documentMapper::toArgumentResponse)
                .orElseThrow(ArgumentNotFoundException::new);
    }

    public ArgumentPageResponse getArguments(Integer debateId, String cursor, String direction, int limit) {
        int capped = Math.min(Math.max(limit, 1), 100);
        int fetchLimit = capped + 1;

        if (cursor == null) {
            var arguments = repository.findRecentArguments(debateId, fetchLimit);
            boolean hasOlder = arguments.size() > capped;
            if (hasOlder) arguments = arguments.subList(0, capped);
            return documentMapper.toArgumentPageResponse(
                    arguments.stream().map(documentMapper::toArgumentResponse).toList(),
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
                    arguments.stream().map(documentMapper::toArgumentResponse).toList(),
                    false,
                    hasNewer
            );
        }

        var arguments = repository.findArgumentsBefore(debateId, cursorCreatedAt, fetchLimit);
        boolean hasOlder = arguments.size() > capped;
        if (hasOlder) arguments = arguments.subList(0, capped);
        return documentMapper.toArgumentPageResponse(
                arguments.stream().map(documentMapper::toArgumentResponse).toList(),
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
