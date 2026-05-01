package com.founder.debateapp.entity.debate;

import com.founder.debateapp.entity.BaseEntity;
import com.founder.debateapp.entity.user.User;
import jakarta.persistence.*;
import lombok.*;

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

    @Column(nullable = false, unique = true, length = 500)
    private String slug;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String topic;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_id", nullable = false)
    private User creator;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DebateStatus status = DebateStatus.DRAFT;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DebateFormat format = DebateFormat.ONE_VS_ONE;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DebateVisibility visibility = DebateVisibility.PUBLIC;

    @Builder.Default
    @Column(nullable = false, length = 5)
    private String language = "tr";

    @Builder.Default
    @Column(name = "max_participants", nullable = false)
    private Integer maxParticipants = 2;

    @Column(name = "min_upvotes_to_win")
    private Integer minUpvotesToWin;

    @Column(name = "scheduled_at")
    private Instant scheduledAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    @Column(name = "cover_image_url", length = 500)
    private String coverImageUrl;

    @Column(columnDefinition = "TEXT")
    private String rules;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "debate_tags",
            joinColumns = @JoinColumn(name = "debate_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    @Builder.Default
    private Set<Tag> tags = new HashSet<>();

    @OneToMany(mappedBy = "debate", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<DebateParticipant> participants = new ArrayList<>();

    @OneToMany(mappedBy = "debate", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Vote> votes = new ArrayList<>();

    @OneToOne(mappedBy = "debate", cascade = CascadeType.ALL, orphanRemoval = true)
    private DebateOutcome outcome;
}
