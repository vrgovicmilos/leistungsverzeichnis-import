package dev.vrgovic.lv.catalog;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface CatalogStateRepository extends JpaRepository<CatalogState, Long> {

  /** Creates the tenant's row at version 0 unless it exists; safe when two commits race. */
  @Modifying
  @Query(
      value =
          "INSERT INTO catalog_state (tenant_id, version) VALUES (:tenantId, 0)"
              + " ON DUPLICATE KEY UPDATE tenant_id = tenant_id",
      nativeQuery = true)
  void createIfMissing(@Param("tenantId") long tenantId);

  /** {@code SELECT ... FOR UPDATE}: holds the row lock until the transaction ends. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from CatalogState s where s.tenantId = :tenantId")
  Optional<CatalogState> findForUpdate(@Param("tenantId") long tenantId);
}
