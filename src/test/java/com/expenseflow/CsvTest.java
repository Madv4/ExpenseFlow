package com.expenseflow;

import static org.assertj.core.api.Assertions.*;

import com.expenseflow.util.Csv;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CsvTest {
  @Test
  void escapesQuotesCommasAndNewlines() {
    assertThat(Csv.cell("a,\"b\"\nnext")).isEqualTo("\"a,\"\"b\"\"\nnext\"");
    assertThat(Csv.cell(null)).isEqualTo("\"\"");
  }

  @ParameterizedTest
  @ValueSource(strings = {"=1+1", "+cmd", "-2+3", "@SUM(A1)", "  =1", "\t=1", "\r=1", "\n=1"})
  void neutralizesSpreadsheetFormulas(String input) {
    assertThat(Csv.cell(input)).startsWith("\"'");
  }
}
