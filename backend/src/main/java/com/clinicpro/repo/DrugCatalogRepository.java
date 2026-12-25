package com.clinicpro.repo;

import com.clinicpro.domain.DrugCatalog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DrugCatalogRepository extends JpaRepository<DrugCatalog, Long> {

    /**
     * Catalog search: case-insensitive contains on DCI or brand name.
     * q is a pre-built LIKE pattern (or null for "all"); activeOnly hides
     * deactivated entries (the prescription builder passes true).
     */
    @Query("select d from DrugCatalog d "
            + "where (:q is null or lower(d.dci) like :q or lower(d.brandName) like :q) "
            + "and (:activeOnly = false or d.active = true) "
            + "order by d.dci asc, d.brandName asc")
    List<DrugCatalog> search(@Param("q") String q, @Param("activeOnly") boolean activeOnly);
}
