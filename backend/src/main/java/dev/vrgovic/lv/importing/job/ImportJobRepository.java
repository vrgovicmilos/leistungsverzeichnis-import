package dev.vrgovic.lv.importing.job;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Every lookup includes the tenant, so another tenant's job is simply not found. */
interface ImportJobRepository extends JpaRepository<ImportJob, UUID> {

  Optional<ImportJob> findByIdAndTenantId(UUID id, long tenantId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select j from ImportJob j where j.id = :id and j.tenantId = :tenantId")
  Optional<ImportJob> findForUpdate(@Param("id") UUID id, @Param("tenantId") long tenantId);
}
