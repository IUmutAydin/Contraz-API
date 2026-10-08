package com.founder.debateservice.entity.debate;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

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

    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(columnDefinition = "participant_side")
    private ParticipantSide winningSide;

    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "result_type")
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

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "mvp_votes", columnDefinition = "jsonb")
    private List<MvpVoteResult> mvpVotes;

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
