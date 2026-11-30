package com.expenseflow.util;

public final class Csv {
  private Csv() {}

  public static String cell(String value) {
    if (value == null) value = "";
    // Inspect past whitespace/control characters, then neutralize the original cell.
    int first = 0;
    while (first < value.length()
        && (Character.isWhitespace(value.charAt(first))
            || Character.isISOControl(value.charAt(first)))) first++;
    if (first < value.length() && "=+-@".indexOf(value.charAt(first)) >= 0
        || !value.isEmpty() && "\t\r\n".indexOf(value.charAt(0)) >= 0) value = "'" + value;
    return "\"" + value.replace("\"", "\"\"") + "\"";
  }
}
