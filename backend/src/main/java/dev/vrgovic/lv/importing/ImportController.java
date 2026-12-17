package dev.vrgovic.lv.importing;

import dev.vrgovic.lv.importing.issue.Check;
import dev.vrgovic.lv.importing.issue.Severity;
import dev.vrgovic.lv.importing.job.ImportJobException;
import dev.vrgovic.lv.importing.job.ImportJobService;
import dev.vrgovic.lv.importing.job.ImportJobView;
import dev.vrgovic.lv.importing.job.IssuePage;
import dev.vrgovic.lv.tenancy.TenantId;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Upload, read and commit of import jobs for the current tenant. */
@RestController
@RequestMapping("/api/imports")
class ImportController {

  private final ImportJobService jobs;

  ImportController(ImportJobService jobs) {
    this.jobs = jobs;
  }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  ResponseEntity<ImportJobView> upload(
      TenantId tenant, @RequestPart(name = "file", required = false) MultipartFile file)
      throws IOException {
    if (file == null) {
      throw ImportJobException.fileRequired();
    }
    ImportJobView job;
    try (InputStream in = file.getInputStream()) {
      job = jobs.upload(tenant, file.getOriginalFilename(), in);
    }
    return ResponseEntity.created(URI.create("/api/imports/" + job.id())).body(job);
  }

  @GetMapping("/{id}")
  ImportJobView get(TenantId tenant, @PathVariable String id) {
    return jobs.get(tenant, id);
  }

  @GetMapping("/{id}/issues")
  IssuePage issues(
      TenantId tenant,
      @PathVariable String id,
      @RequestParam(required = false) Check check,
      @RequestParam(required = false) Severity severity,
      @RequestParam(required = false) String sheet,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "50") int size) {
    return jobs.issues(tenant, id, check, severity, sheet, page, size);
  }

  /** A missing body or field means {@code confirmRemovals = false}. */
  @PostMapping("/{id}/commit")
  ImportJobView commit(
      TenantId tenant,
      @PathVariable String id,
      @RequestBody(required = false) CommitRequest request) {
    return jobs.commit(
        tenant, id, request != null && Boolean.TRUE.equals(request.confirmRemovals()));
  }

  record CommitRequest(Boolean confirmRemovals) {}
}
