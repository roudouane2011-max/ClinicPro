package com.clinicpro.repo;

import com.clinicpro.domain.AccessLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccessLogRepository extends JpaRepository<AccessLog, Long> {
    List<AccessLog> findAllByOrderByIdDesc(Pageable pageable);
    long countByActionAndSuccess(String action, boolean success);
}
