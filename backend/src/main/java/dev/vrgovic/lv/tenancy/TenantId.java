package dev.vrgovic.lv.tenancy;

/** The tenant (a customer's economic unit) a request acts for. Always positive. */
public record TenantId(long value) {

  /** Used when a request names no tenant; there is no authentication. */
  public static final TenantId DEFAULT = new TenantId(1);

  public TenantId {
    if (value <= 0) {
      throw new IllegalArgumentException("Tenant id must be positive, was " + value);
    }
  }
}
