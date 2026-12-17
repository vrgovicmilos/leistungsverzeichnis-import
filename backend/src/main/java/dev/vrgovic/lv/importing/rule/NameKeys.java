package dev.vrgovic.lv.importing.rule;

import com.ibm.icu.text.CollationKey;
import com.ibm.icu.text.Collator;
import com.ibm.icu.util.ULocale;

/**
 * Comparison keys for names and codes that match the catalog's MySQL collation utf8mb4_0900_as_ci
 * (UCA root, case-insensitive, accent-sensitive): "Büro" = "büro", "Büro" ≠ "Buro", "Straße" ≠
 * "Strasse". ICU4J is used because the JDK collator treats ß and ss as equal at this strength,
 * unlike MySQL; {@code CollationComparisonTest} checks the agreement. Not thread-safe: create one
 * per validation run.
 */
public final class NameKeys {

  private final Collator collator;

  public NameKeys() {
    collator = Collator.getInstance(ULocale.ROOT);
    collator.setStrength(Collator.SECONDARY);
    collator.setDecomposition(Collator.CANONICAL_DECOMPOSITION);
  }

  /** Values with equal keys are the same name in the database. */
  public CollationKey key(String value) {
    return collator.getCollationKey(value);
  }
}
