package com.founder.userservice.repository.moderation;

import com.founder.userservice.entity.moderation.ModerationReport;
import com.founder.userservice.entity.moderation.ModerationReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ModerationReportRepository extends JpaRepository<ModerationReport, Integer>,
        JpaSpecificationExecutor<ModerationReport> {

    Optional<ModerationReport> findBySourceRequestId(UUID sourceRequestId);

    Page<ModerationReport> findAllByDeletedFalse(Pageable pageable);

    Page<ModerationReport> findAllByStatusAndDeletedFalse(
            ModerationReportStatus status,
            Pageable pageable);

    Optional<ModerationReport> findByIdAndDeletedFalse(Integer id);

}
