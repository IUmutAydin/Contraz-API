package com.founder.debateapp.repository.outbox;

import com.founder.debateapp.entity.outbox.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findAllByProcessedFalseOrderByCreatedAtAsc(Pageable pageable);

    Optional<OutboxEvent> findTopByAggregateTypeAndAggregateIdAndProcessedFalse(
            AggregateType aggregateType, String aggregateId
    );
}
