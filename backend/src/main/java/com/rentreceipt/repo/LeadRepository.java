package com.rentreceipt.repo;

import com.rentreceipt.domain.Lead;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeadRepository extends JpaRepository<Lead, UUID> {
    Optional<Lead> findBySessionId(UUID sessionId);

    List<Lead> findByScoreGreaterThanEqualOrderByScoreDescCreatedAtDesc(int minScore);
}
