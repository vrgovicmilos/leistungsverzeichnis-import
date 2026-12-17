package dev.vrgovic.lv.catalog;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface CleaningPerformanceTypeRepository extends JpaRepository<CleaningPerformanceType, Long> {

  /** A tenant's performance types with their category, by name. */
  @Query(
      """
      select p from CleaningPerformanceType p join fetch p.cleaningCategory
      where p.tenantId = :tenantId
      order by p.name
      """)
  List<CleaningPerformanceType> findForReading(@Param("tenantId") long tenantId);

  List<CleaningPerformanceType> findByTenantId(long tenantId);
}
