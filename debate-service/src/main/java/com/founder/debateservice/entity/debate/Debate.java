package com.founder.debateservice.entity.debate;

import com.founder.debateservice.entity.BaseEntity;
import com.founder.debateservice.entity.club.Club;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "debates")
public class Debate extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "debate_id")
    private Integer id;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "creator_id", nullable = false)
    private Integer creatorId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "club_id")
    private Club club;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "debate_status")
    private DebateStatus status = DebateStatus.DRAFT;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "debate_format")
    private DebateFormat format = DebateFormat.ONE_VS_ONE;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "debate_visibility")
    private DebateVisibility visibility = DebateVisibility.PUBLIC;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "vote_status", nullable = false, columnDefinition = "vote_status")
    private VoteStatus voteStatus = VoteStatus.CLOSED;

    @Column(name = "vote_ends_at")
    private Instant voteEndsAt;

    @Builder.Default
    @Column(nullable = false, length = 5)
    private String language = "tr";

    @Builder.Default
    @Column(name = "max_participants", nullable = false)
    private Integer maxParticipants = 200;

    @Builder.Default
    @Column(name = "max_debaters", nullable = false)
    private Integer maxDebaters = 20;

    @Column(name = "scheduled_at")
    private Instant scheduledAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    @Column(columnDefinition = "TEXT")
    private String rules;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "debate_tags",
            joinColumns = @JoinColumn(name = "debate_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    @Builder.Default
    private Set<Tag> tags = new HashSet<>();

    @OneToMany(mappedBy = "debate", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.LAZY)
    @Builder.Default
    private List<DebateParticipant> participants = new ArrayList<>();

    @OneToMany(mappedBy = "debate", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.LAZY)
    @Builder.Default
    private List<Vote> votes = new ArrayList<>();

    @OneToOne(mappedBy = "debate", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private DebateOutcome outcome;
}
