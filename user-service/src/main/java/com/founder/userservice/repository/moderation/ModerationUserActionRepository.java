package com.founder.userservice.repository.moderation;

import com.founder.userservice.entity.moderation.ModerationUserAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ModerationUserActionRepository extends JpaRepository<ModerationUserAction, Integer> {

    Optional<ModerationUserAction> findByReportIdAndDeletedFalse(Integer reportId);

}
