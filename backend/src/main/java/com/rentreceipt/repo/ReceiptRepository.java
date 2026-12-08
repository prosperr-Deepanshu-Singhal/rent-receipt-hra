package com.rentreceipt.repo;

import com.rentreceipt.domain.Receipt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReceiptRepository extends JpaRepository<Receipt, UUID> {
    List<Receipt> findByRentDetailsIdOrderByPeriodStartAsc(UUID rentDetailsId);

    Optional<Receipt> findByReceiptNo(String receiptNo);

    boolean existsByReceiptNo(String receiptNo);
}
