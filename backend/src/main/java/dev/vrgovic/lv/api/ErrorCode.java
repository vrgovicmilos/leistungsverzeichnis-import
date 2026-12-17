package dev.vrgovic.lv.api;

import org.springframework.http.HttpStatus;

/**
 * Stable error codes of the API. The frontend maps each code to a localized message; the title is
 * English and meant for developers and logs.
 */
public enum ErrorCode {
  TENANT_ID_INVALID(HttpStatus.BAD_REQUEST, "Invalid tenant id");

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
