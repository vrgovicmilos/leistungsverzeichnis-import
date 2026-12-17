package dev.vrgovic.lv.tenancy;

import dev.vrgovic.lv.api.ApiException;
import dev.vrgovic.lv.api.ErrorCode;
import java.util.Map;

/** The {@code X-Tenant-Id} header is present but is not a positive whole number. */
class InvalidTenantIdException extends ApiException {

  InvalidTenantIdException(String receivedValue) {
    super(
        ErrorCode.TENANT_ID_INVALID,
        "Header "
            + TenantIdArgumentResolver.HEADER
            + " must be a positive whole number, got \""
            + receivedValue
            + "\"",
        Map.of("header", TenantIdArgumentResolver.HEADER, "value", receivedValue));
  }
}
