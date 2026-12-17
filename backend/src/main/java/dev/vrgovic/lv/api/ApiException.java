package dev.vrgovic.lv.api;

import java.util.Map;

/**
 * Base class for errors returned to API clients. Carries a stable {@link ErrorCode}, an English
 * detail (the exception message) and the values a localized message needs.
 */
public abstract class ApiException extends RuntimeException {

  private final ErrorCode code;
  private final Map<String, Object> params;

  protected ApiException(ErrorCode code, String detail, Map<String, Object> params) {
    super(detail);
    this.code = code;
    this.params = Map.copyOf(params);
  }

  public ErrorCode code() {
    return code;
  }

  public Map<String, Object> params() {
    return params;
  }
}
