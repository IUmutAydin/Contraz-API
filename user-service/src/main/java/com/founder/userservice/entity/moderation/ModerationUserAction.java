package com.founder.userservice.entity.moderation;

import com.founder.userservice.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "moderation_user_actions")
public class ModerationUserAction extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "report_id")
    private Integer reportId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "moderation_action_decision")
    private ModerationActionDecision decision;

    @Column(name = "target_user_id", nullable = false)
    private Integer targetUserId;

    @Column(name = "ends_at")
    private Instant endsAt;

    @Column(name = "reason_code", length = 32)
    private String reasonCode;

    @Column(length = 1000)
    private String note;

    @Column(name = "admin_user_id", nullable = false)
    private Integer adminUserId;

    @Column(name = "updated_by_admin_id")
    private Integer updatedByAdminId;
}
