package dev.vrgovic.lv.api;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A request parameter or body that cannot be used; {@code value} is null for an unreadable body.
 */
public class RequestInvalidException extends ApiException {

  public RequestInvalidException(String parameter, String value) {
    super(ErrorCode.REQUEST_INVALID, detail(parameter, value), params(parameter, value));
  }

  private static String detail(String parameter, String value) {
    return value == null
        ? "Request " + parameter + " cannot be read"
        : "Invalid value '" + value + "' for parameter " + parameter;
  }

  private static Map<String, Object> params(String parameter, String value) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("parameter", parameter);
    if (value != null) {
      params.put("value", value);
    }
    return params;
  }
}
