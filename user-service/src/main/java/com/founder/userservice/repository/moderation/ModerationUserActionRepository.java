package com.founder.userservice.repository.moderation;

import com.founder.userservice.entity.moderation.ModerationUserAction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ModerationUserActionRepository extends JpaRepository<ModerationUserAction, Integer> {

    Optional<ModerationUserAction> findByReportIdAndDeletedFalse(Integer reportId);
}
