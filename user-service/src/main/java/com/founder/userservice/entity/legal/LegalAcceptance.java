package com.founder.userservice.entity.legal;

import com.founder.userservice.entity.BaseEntity;
import com.founder.userservice.entity.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(
        name = "legal_acceptances",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_legal_acceptances_user_document",
                columnNames = {"user_id", "document_key", "document_version", "locale"}
        )
)
public class LegalAcceptance extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_key", nullable = false, length = 40)
    private LegalDocumentKey documentKey;

    @Column(name = "document_version", nullable = false, length = 100)
    private String documentVersion;

    @Column(nullable = false, length = 20)
    private String locale;

    @Column(name = "accepted_at", nullable = false)
    private Instant acceptedAt;
}
