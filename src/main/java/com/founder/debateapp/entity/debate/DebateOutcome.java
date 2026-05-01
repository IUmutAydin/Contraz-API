package com.founder.debateapp.entity.debate;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "debate_outcomes")
public class DebateOutcome {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "outcome_id")
    private Integer id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "debate_id", nullable = false, unique = true)
    private Debate debate;

    @Enumerated(EnumType.STRING)
    private ParticipantSide winningSide;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ResultType resultType;

    @Builder.Default
    @Column(name = "total_votes_cast", nullable = false)
    private Integer totalVotesCast = 0;

    @Builder.Default
    @Column(name = "for_votes", nullable = false)
    private Integer forVotes = 0;

    @Builder.Default
    @Column(name = "against_votes", nullable = false)
    private Integer againstVotes = 0;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(name = "decided_at", nullable = false)
    private Instant decidedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }
}
