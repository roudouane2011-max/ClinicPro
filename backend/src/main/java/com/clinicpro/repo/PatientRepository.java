package com.clinicpro.repo;

import com.clinicpro.domain.Patient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, Long> {

    Optional<Patient> findByIdAndDeletedAtIsNull(Long id);

    /** Highest file number ever assigned (soft-deleted rows included: numbers are never reused). */
    @Query("SELECT COALESCE(MAX(p.fileNo), 0) FROM Patient p")
    long findMaxFileNo();

    long countByDeletedAtIsNull();

    /** Item 7 reports: patients whose file was created inside [from, to). */
    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(LocalDateTime from, LocalDateTime to);

    /**
     * Active (non-deleted) patients, newest first, capped by the caller.
     * qLike is a lowercase %...% pattern matched against names and phones;
     * fileNo matches the file number exactly when the query text is numeric.
     */
    @Query("SELECT p FROM Patient p WHERE p.deletedAt IS NULL AND (" +
            ":qLike IS NULL " +
            "OR LOWER(p.lastName) LIKE :qLike " +
            "OR LOWER(p.firstName) LIKE :qLike " +
            "OR p.phone LIKE :qRaw " +
            "OR p.phone2 LIKE :qRaw " +
            "OR p.fileNo = :fileNo) " +
            "ORDER BY p.id DESC")
    List<Patient> search(@Param("qLike") String qLike,
                         @Param("qRaw") String qRaw,
                         @Param("fileNo") Long fileNo,
                         org.springframework.data.domain.Pageable pageable);

    /**
     * Item C1 public-booking patient matching: active patients whose phone
     * or phone2 ENDS WITH the given digit suffix (the caller passes
     * "%" + the last 9 digits of the normalized number, which matches the
     * local 0-form, the +213 form and the 00213 form alike). Oldest file
     * first so the caller can attach to the earliest matching patient.
     */
    @Query("SELECT p FROM Patient p WHERE p.deletedAt IS NULL AND (" +
            "p.phone LIKE :suffix OR p.phone2 LIKE :suffix) ORDER BY p.id ASC")
    List<Patient> findByPhoneSuffix(@Param("suffix") String suffix,
                                    org.springframework.data.domain.Pageable pageable);
}
