package com.clinicpro.repo;

import com.clinicpro.domain.CashClosing;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface CashClosingRepository extends JpaRepository<CashClosing, Long> {

    Optional<CashClosing> findByClosingDate(LocalDate closingDate);

    boolean existsByClosingDate(LocalDate closingDate);
}
