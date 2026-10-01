package com.founder.userservice.repository.moderation;

import com.founder.userservice.entity.moderation.ModerationContentAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ModerationContentActionRepository extends JpaRepository<ModerationContentAction, Integer> {

    Optional<ModerationContentAction> findByReportIdAndDeletedFalse(Integer reportId);

}
