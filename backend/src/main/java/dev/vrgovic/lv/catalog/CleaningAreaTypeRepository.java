package dev.vrgovic.lv.catalog;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface CleaningAreaTypeRepository extends JpaRepository<CleaningAreaType, Long> {

  List<CleaningAreaType> findByTenantIdOrderByNameAsc(long tenantId);
}
