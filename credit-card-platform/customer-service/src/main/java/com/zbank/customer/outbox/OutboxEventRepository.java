package com.zbank.customer.outbox;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    /** Oldest first, so events are published in the order they were written. */
    List<OutboxEvent> findByStatusOrderByIdAsc(OutboxStatus status, Limit limit);

    long countByStatus(OutboxStatus status);

    @Modifying
    @Query("delete from OutboxEvent e where e.status = :status and e.sentAt < :before")
    int deleteSentBefore(@Param("status") OutboxStatus status, @Param("before") Instant before);
}
