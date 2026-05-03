package com.founder.debateapp.seeder;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.DebateChatDocument;
import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.*;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.entity.user.UserProfile;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.TagRepository;
import com.founder.debateapp.repository.mongo.*;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.repository.user.UserProfileRepository;
import com.founder.debateapp.repository.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
@Order(1)
public class MongoSeeder implements ApplicationRunner {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final DebateRepository debateRepository;
    private final DebateParticipantRepository participantRepository;
    private final TagRepository tagRepository;

    private final DebateSessionMongoRepository sessionMongoRepo;
    private final DebateParticipantMongoRepository participantMongoRepo;
    private final DebateActionMongoRepository actionMongoRepo;
    private final DebateChatMongoRepository chatMongoRepo;
    private final MongoUserProfileRepository userProfileMongoRepo;
    private final MongoTemplate mongoTemplate;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        log.info("[MongoSeeder] Starting...");

        seedUserProfiles();
        seedDebateSessions();
        seedParticipants();
        seedArgumentsAndReactions();
        seedChatMessages();

        log.info("[MongoSeeder] Completed.");
    }

    private UserEmbed toEmbed(User user) {
        return UserEmbed.builder()
                .userId(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .userName(user.getUserNameField())
                .build();
    }

    private void seedUserProfiles() {
        if (mongoTemplate.count(new org.springframework.data.mongodb.core.query.Query(), UserProfileDocument.class) > 0) {
            log.info("[MongoSeeder] user_profiles already exist, skipping.");
            return;
        }

        Map<Integer, User> userMap = userRepository.findAll().stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        List<UserProfile> profiles = userProfileRepository.findAll();
        for (UserProfile profile : profiles) {
            User user = userMap.get(profile.getUser().getId());
            UserProfileDocument doc = UserProfileDocument.builder()
                    .userId(user.getId())
                    .firstName(user.getFirstName())
                    .lastName(user.getLastName())
                    .userName(user.getUserNameField())
                    .email(user.getEmail())
                    .enabled(user.isEnabled())
                    .bio(profile.getBio())
                    .education(profile.getEducation())
                    .profilePictureUrl(profile.getProfilePictureUrl())
                    .location(profile.getLocation())
                    .build();
            userProfileMongoRepo.save(doc);
        }
        log.info("[MongoSeeder] {} user_profile documents created.", profiles.size());
    }

    private void seedDebateSessions() {
        if (mongoTemplate.count(new org.springframework.data.mongodb.core.query.Query(), DebateSessionDocument.class) > 0) {
            log.info("[MongoSeeder] debate_sessions already exist, skipping.");
            return;
        }

        List<Debate> debates = debateRepository.findAll();
        for (Debate debate : debates) {
            DebateSessionDocument doc = DebateSessionDocument.builder()
                    .debateId(debate.getId())
                    .title(debate.getTitle())
                    .slug(debate.getSlug())
                    .description(debate.getDescription())
                    .topic(debate.getTopic())
                    .coverImageUrl(debate.getCoverImageUrl())
                    .rules(debate.getRules())
                    .minUpvotesToWin(debate.getMinUpvotesToWin())
                    .tags(debate.getTags().stream().map(Tag::getName).collect(Collectors.toList()))
                    .creator(toEmbed(debate.getCreator()))
                    .status(debate.getStatus().name())
                    .format(debate.getFormat().name())
                    .visibility(debate.getVisibility().name())
                    .language(debate.getLanguage())
                    .maxParticipants(debate.getMaxParticipants())
                    .scheduledAt(debate.getScheduledAt())
                    .startedAt(debate.getStartedAt())
                    .endedAt(debate.getEndedAt())
                    .durationMinutes(debate.getDurationMinutes())
                    .deleted(debate.isDeleted())
                    .build();
            sessionMongoRepo.save(doc);
        }
        log.info("[MongoSeeder] {} debate_session documents created.", debates.size());
    }

    private void seedParticipants() {
        if (mongoTemplate.count(new org.springframework.data.mongodb.core.query.Query(), DebateParticipantDocument.class) > 0) {
            log.info("[MongoSeeder] debate_participants already exist, skipping.");
            return;
        }

        List<Debate> debates = debateRepository.findAll();
        for (Debate debate : debates) {
            List<DebateParticipant> participants = participantRepository.findByDebateId(debate.getId());
            if (participants.isEmpty()) continue;

            SessionEmbed session = SessionEmbed.builder()
                    .debateId(debate.getId())
                    .topic(debate.getTopic())
                    .format(debate.getFormat().name())
                    .status(debate.getStatus().name())
                    .build();

            List<ParticipantItem> items = participants.stream()
                    .map(p -> ParticipantItem.builder()
                            .participantId(p.getId())
                            .user(toEmbed(p.getUser()))
                            .side(p.getSide() != null ? p.getSide().name() : null)
                            .role(p.getRole().name())
                            .status(p.getStatus().name())
                            .createdAt(p.getCreatedAt())
                            .build())
                    .collect(Collectors.toList());

            List<EventItem> events = buildEvents(debate, participants);

            DebateParticipantDocument doc = DebateParticipantDocument.builder()
                    .session(session)
                    .participants(items)
                    .events(events)
                    .build();
            participantMongoRepo.save(doc);
        }
        log.info("[MongoSeeder] {} debate_participant documents created.", debates.size());
    }

    private List<EventItem> buildEvents(Debate debate, List<DebateParticipant> participants) {
        List<EventItem> events = new ArrayList<>();
        for (DebateParticipant p : participants) {
            if (p.getStatus() == ParticipantStatus.ACCEPTED) {
                events.add(EventItem.builder()
                        .participantId(p.getId())
                        .user(toEmbed(p.getUser()))
                        .event(p.getRole() == ParticipantRole.CREATOR ? "CREATED" : "JOINED")
                        .timestamp(p.getCreatedAt())
                        .build());
            } else if (p.getStatus() == ParticipantStatus.INVITED) {
                events.add(EventItem.builder()
                        .participantId(p.getId())
                        .user(toEmbed(p.getUser()))
                        .event("INVITED")
                        .timestamp(p.getCreatedAt())
                        .build());
            }
        }
        events.sort(Comparator.comparing(EventItem::getTimestamp));
        return events;
    }

    private void seedArgumentsAndReactions() {
        if (mongoTemplate.count(new org.springframework.data.mongodb.core.query.Query(), DebateActionDocument.class) > 0) {
            log.info("[MongoSeeder] debate_actions already exist, skipping.");
            return;
        }

        List<Debate> liveDebates = debateRepository.findAll().stream()
                .filter(d -> d.getStatus() == DebateStatus.LIVE || d.getStatus() == DebateStatus.COMPLETED)
                .collect(Collectors.toList());

        for (Debate debate : liveDebates) {
            List<DebateParticipant> participants = participantRepository.findByDebateId(debate.getId());
            List<DebateParticipant> active = participants.stream()
                    .filter(p -> p.getStatus() == ParticipantStatus.ACCEPTED && p.getSide() != ParticipantSide.OBSERVER)
                    .collect(Collectors.toList());

            if (active.isEmpty()) continue;

            SessionEmbed session = SessionEmbed.builder()
                    .debateId(debate.getId())
                    .topic(debate.getTopic())
                    .format(debate.getFormat().name())
                    .status(debate.getStatus().name())
                    .build();

            List<ArgumentItem> arguments = generateArguments(active, debate.getStatus() == DebateStatus.COMPLETED ? 4 : 3);
            List<ReactionItem> reactions = generateReactions(arguments, participants);

            DebateActionDocument doc = DebateActionDocument.builder()
                    .session(session)
                    .arguments(arguments)
                    .reactions(reactions)
                    .build();
            actionMongoRepo.save(doc);
        }
        log.info("[MongoSeeder] {} debate_action documents created.", liveDebates.size());
    }

    private List<ArgumentItem> generateArguments(List<DebateParticipant> activeParticipants, int perParticipant) {
        List<ArgumentItem> arguments = new ArrayList<>();
        String[][] contentBySide = {
                {"Bu konuda açık kanıtlar var ve destekliyorum.", "Veriler bu yönde ilerlediğini gösteriyor.", "Uzman görüşleri de bu tarafı doğruluyor.", "Tarihsel süreç de bunu kanıtlıyor."},
                {"Buna katılmıyorum, aksine birçok örnek var.", "Riskleri göz ardı etmemeliyiz.", "Alternatif çözümler daha mantıklı.", "Uzun vadeli etkileri düşündüğümüzde tehlikeli."}
        };

        int argIndex = 0;
        for (int round = 0; round < perParticipant; round++) {
            for (DebateParticipant p : activeParticipants) {
                int sideIdx = p.getSide() == ParticipantSide.FOR ? 0 : 1;
                int contentIdx = round % contentBySide[sideIdx].length;
                arguments.add(ArgumentItem.builder()
                        .argumentId(UUID.randomUUID().toString())
                        .participantId(p.getId())
                        .user(toEmbed(p.getUser()))
                        .side(p.getSide().name())
                        .content(contentBySide[sideIdx][contentIdx])
                        .createdAt(Instant.now().minusSeconds((perParticipant * activeParticipants.size() - argIndex) * 120L))
                        .build());
                argIndex++;
            }
        }
        return arguments;
    }

    private List<ReactionItem> generateReactions(List<ArgumentItem> arguments, List<DebateParticipant> allParticipants) {
        List<ReactionItem> reactions = new ArrayList<>();
        String[] reactionTypes = {"AGREE", "DISAGREE", "INSIGHTFUL", "LIKE"};
        Random random = new Random(42);

        for (ArgumentItem arg : arguments) {
            int numReactions = random.nextInt(3);
            Set<Integer> usedUsers = new HashSet<>();
            for (int i = 0; i < numReactions; i++) {
                DebateParticipant reactor = allParticipants.get(random.nextInt(allParticipants.size()));
                if (usedUsers.contains(reactor.getUser().getId())) continue;
                usedUsers.add(reactor.getUser().getId());
                reactions.add(ReactionItem.builder()
                        .argumentId(arg.getArgumentId())
                        .user(toEmbed(reactor.getUser()))
                        .type(reactionTypes[random.nextInt(reactionTypes.length)])
                        .createdAt(arg.getCreatedAt().plusSeconds(30 + random.nextInt(60)))
                        .build());
            }
        }
        return reactions;
    }

    private void seedChatMessages() {
        if (mongoTemplate.count(new org.springframework.data.mongodb.core.query.Query(), DebateChatDocument.class) > 0) {
            log.info("[MongoSeeder] debate_chat already exist, skipping.");
            return;
        }

        List<Debate> liveDebates = debateRepository.findAll().stream()
                .filter(d -> d.getStatus() == DebateStatus.LIVE || d.getStatus() == DebateStatus.COMPLETED)
                .collect(Collectors.toList());

        for (Debate debate : liveDebates) {
            List<DebateParticipant> participants = participantRepository.findByDebateId(debate.getId());
            List<DebateParticipant> active = participants.stream()
                    .filter(p -> p.getStatus() == ParticipantStatus.ACCEPTED)
                    .collect(Collectors.toList());

            if (active.isEmpty()) continue;

            SessionEmbed session = SessionEmbed.builder()
                    .debateId(debate.getId())
                    .topic(debate.getTopic())
                    .format(debate.getFormat().name())
                    .status(debate.getStatus().name())
                    .build();

            List<MessageItem> messages = generateMessages(active, debate.getStatus() == DebateStatus.COMPLETED ? 8 : 5);

            DebateChatDocument doc = DebateChatDocument.builder()
                    .session(session)
                    .messages(messages)
                    .build();
            chatMongoRepo.save(doc);
        }
        log.info("[MongoSeeder] {} debate_chat documents created.", liveDebates.size());
    }

    private List<MessageItem> generateMessages(List<DebateParticipant> activeParticipants, int perParticipant) {
        List<MessageItem> messages = new ArrayList<>();
        String[] chatContents = {
                "Merhaba, tartışmaya hazır mısınız?",
                "Bu konuda birkaç önemli nokta var.",
                "Kaynak paylaşabilir misiniz?",
                "Katılıyorum, bu önemli bir argüman.",
                "Ama diğer yandan şunu da düşünmeliyiz.",
                "İyi bir nokta, bunu da ekleyeyim.",
                "Zaman azalıyor, özetleyelim.",
                "Teşekkürler, verimli bir tartışma oldu."
        };

        int msgIndex = 0;
        for (int round = 0; round < perParticipant; round++) {
            for (DebateParticipant p : activeParticipants) {
                messages.add(MessageItem.builder()
                        .messageId(UUID.randomUUID().toString())
                        .user(toEmbed(p.getUser()))
                        .content(chatContents[msgIndex % chatContents.length])
                        .createdAt(Instant.now().minusSeconds((perParticipant * activeParticipants.size() - msgIndex) * 60L))
                        .deleted(false)
                        .build());
                msgIndex++;
            }
        }
        return messages;
    }
}
