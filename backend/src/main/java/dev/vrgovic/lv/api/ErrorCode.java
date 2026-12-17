package dev.vrgovic.lv.api;

import org.springframework.http.HttpStatus;

/**
 * Stable error codes of the API. The frontend maps each code to a localized message; the title is
 * English and meant for developers and logs.
 */
public enum ErrorCode {
  TENANT_ID_INVALID(HttpStatus.BAD_REQUEST, "Invalid tenant id"),
  REQUEST_INVALID(HttpStatus.BAD_REQUEST, "Invalid request parameter or body"),
  FILE_REQUIRED(HttpStatus.BAD_REQUEST, "No file uploaded"),
  FILE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "Uploaded file too large"),
  IMPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "Import job not found"),
  IMPORT_ALREADY_COMMITTED(HttpStatus.CONFLICT, "Import job already committed"),
  IMPORT_INVALID(HttpStatus.CONFLICT, "Import job has errors"),
  IMPORT_STALE(HttpStatus.CONFLICT, "Catalog changed since the preview"),
  REMOVALS_NOT_CONFIRMED(HttpStatus.CONFLICT, "Removals not confirmed");

  private final HttpStatus status;
  private final String title;

  ErrorCode(HttpStatus status, String title) {
    this.status = status;
    this.title = title;
  }

  public HttpStatus status() {
    return status;
  }

  public String title() {
    return title;
  }
}
