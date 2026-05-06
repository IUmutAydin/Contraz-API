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
@Table(name = "votes")
public class Vote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "vote_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "debate_id", nullable = false)
    private Debate debate;

    @Column(name = "voter_id", nullable = false)
    private Integer voterId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ParticipantSide side;

    @Column(name = "voted_at", nullable = false)
    private Instant votedAt;

    @PrePersist
    protected void onCreate() {
        if (votedAt == null) votedAt = Instant.now();
    }
}
