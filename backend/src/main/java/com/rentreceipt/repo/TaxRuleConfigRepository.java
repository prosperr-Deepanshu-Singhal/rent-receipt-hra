package com.rentreceipt.repo;

import com.rentreceipt.domain.TaxRuleConfig;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaxRuleConfigRepository extends JpaRepository<TaxRuleConfig, String> {}
