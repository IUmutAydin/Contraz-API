package com.founder.userservice.repository.outbox;

import com.founder.userservice.entity.outbox.OutboxEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findAllByProcessedFalseOrderByCreatedAtAsc(Pageable pageable);
}
