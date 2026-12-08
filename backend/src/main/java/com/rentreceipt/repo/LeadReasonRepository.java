package com.rentreceipt.repo;

import com.rentreceipt.domain.LeadReason;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LeadReasonRepository extends JpaRepository<LeadReason, UUID> {
    List<LeadReason> findByLeadIdOrderByPointsDesc(UUID leadId);

    void deleteByLeadId(UUID leadId);
}
