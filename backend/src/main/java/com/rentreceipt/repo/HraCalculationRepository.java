package com.rentreceipt.repo;

import com.rentreceipt.domain.HraCalculation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface HraCalculationRepository extends JpaRepository<HraCalculation, UUID> {
    Optional<HraCalculation> findFirstBySessionIdOrderByCreatedAtDesc(UUID sessionId);
}
