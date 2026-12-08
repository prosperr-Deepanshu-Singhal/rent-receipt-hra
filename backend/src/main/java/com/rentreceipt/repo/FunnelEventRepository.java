package com.rentreceipt.repo;

import com.rentreceipt.domain.FunnelEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface FunnelEventRepository extends JpaRepository<FunnelEvent, UUID> {

    /** Distinct sessions per event type, for the visits -> downloads -> leads funnel. */
    @Query("select e.eventType, count(distinct e.sessionId) from FunnelEvent e group by e.eventType")
    List<Object[]> countSessionsByType();
}
