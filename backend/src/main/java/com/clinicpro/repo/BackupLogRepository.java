package com.clinicpro.repo;

import com.clinicpro.domain.BackupLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface BackupLogRepository extends JpaRepository<BackupLog, Long> {

    /** Newest first — the backups screen list. */
    List<BackupLog> findAllByOrderByIdDesc();

    /** Local backups (AUTO/MANUAL), newest first — the retention-prune input. */
    List<BackupLog> findByKindInOrderByIdDesc(Collection<BackupLog.Kind> kinds);
}
