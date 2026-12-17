package dev.vrgovic.lv.catalog;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface CleaningCategoryRepository extends JpaRepository<CleaningCategory, Long> {

  /** A tenant's categories with their area type, by sort order (empty last), then name. */
  @Query(
      """
      select c from CleaningCategory c join fetch c.cleaningAreaType
      where c.tenantId = :tenantId
      order by case when c.sortOrder is null then 1 else 0 end, c.sortOrder, c.name
      """)
  List<CleaningCategory> findForReading(@Param("tenantId") long tenantId);

  List<CleaningCategory> findByTenantId(long tenantId);
}
