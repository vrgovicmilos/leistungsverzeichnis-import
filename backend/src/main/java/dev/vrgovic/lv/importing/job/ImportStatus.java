package dev.vrgovic.lv.importing.job;

/** VALID: no errors, can be committed. INVALID: has errors. COMMITTED: applied to the catalog. */
public enum ImportStatus {
  VALID,
  INVALID,
  COMMITTED
}
