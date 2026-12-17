package dev.vrgovic.lv.importing.workbook;

import java.text.Normalizer;

/** Normalization applied to every cell value before any rule runs. */
public final class Text {

  private Text() {}

  /**
   * Strips leading and trailing whitespace, including non-breaking spaces (which {@link
   * String#strip()} keeps), and normalizes to Unicode NFC.
   */
  public static String normalize(String value) {
    int start = 0;
    int end = value.length();
    while (start < end && isSpace(value.codePointAt(start))) {
      start += Character.charCount(value.codePointAt(start));
    }
    while (end > start && isSpace(value.codePointBefore(end))) {
      end -= Character.charCount(value.codePointBefore(end));
    }
    return Normalizer.normalize(value.substring(start, end), Normalizer.Form.NFC);
  }

  /** Length in Unicode characters, as MySQL's CHAR_LENGTH counts it for utf8mb4. */
  public static int length(String value) {
    return value.codePointCount(0, value.length());
  }

  private static boolean isSpace(int codePoint) {
    return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint);
  }
}
