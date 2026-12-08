package com.rentreceipt.repo;

import com.rentreceipt.domain.RentDetails;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RentDetailsRepository extends JpaRepository<RentDetails, UUID> {
    Optional<RentDetails> findFirstBySessionIdAndActiveTrueOrderByCreatedAtDesc(UUID sessionId);

    List<RentDetails> findBySessionIdAndActiveTrue(UUID sessionId);
}
