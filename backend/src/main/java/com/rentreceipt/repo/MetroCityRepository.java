package com.rentreceipt.repo;

import com.rentreceipt.domain.MetroCity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MetroCityRepository extends JpaRepository<MetroCity, MetroCity.Key> {}
