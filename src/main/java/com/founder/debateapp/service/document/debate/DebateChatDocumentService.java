package com.founder.debateapp.service.document.debate;

import com.founder.debateapp.document.debate.DebateChatDocument;
import com.founder.debateapp.document.debate.embed.MessageItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.repository.MongoDebateChatRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;

@Service
@RequiredArgsConstructor
public class DebateChatDocumentService {

    private final MongoDebateChatRepository repository;

    public DebateChatDocument findByDebateId(Integer debateId) {
        return repository.findBySessionDebateId(debateId);
    }

    public void addMessage(Integer debateId, MessageItem message) {
        var doc = findByDebateId(debateId);
        if (doc == null) {
            doc = DebateChatDocument.builder()
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .messages(new ArrayList<>())
                    .build();
        }
        doc.getMessages().add(message);
        doc.setUpdatedAt(Instant.now());
        repository.save(doc);
    }

    public void editMessage(Integer debateId, String messageId, String newContent) {
        var doc = findByDebateId(debateId);
        if (doc != null) {
            doc.getMessages().stream()
                    .filter(m -> m.getMessageId().equals(messageId))
                    .findFirst()
                    .ifPresent(m -> {
                        m.setContent(newContent);
                        m.setEditedAt(Instant.now());
                    });
            repository.save(doc);
        }
    }
}
