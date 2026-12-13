package de.wortmann.aas2cd;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * U21: unit tests of {@link XsdValues}, which checks values of properties and ranges against
 * their XML Schema data type.
 */
@DisplayName("U21: XsdValues")
class XsdValuesTest {

  /** Valid values, including bounds, signs, whitespace and the special floats. */
  @DisplayName("gültige Werte")
  @ParameterizedTest(name = "{0} {1}")
  @CsvSource(delimiter = '|', value = {
      "xs:boolean|true", "xs:boolean|0", "xs:int|-2147483648", "xs:int|+42", "xs:int|' 7 '",
      "xs:byte|127", "xs:unsignedByte|255", "xs:unsignedLong|18446744073709551615",
      "xs:integer|123456789012345678901234567890", "xs:positiveInteger|1",
      "xs:nonPositiveInteger|0", "xs:decimal|-.5", "xs:decimal|3.", "xs:double|1.5E-3",
      "xs:double|INF", "xs:float|NaN", "xs:date|2024-02-29", "xs:date|2024-02-29+01:00",
      "xs:dateTime|2024-02-29T12:30:00Z", "xs:dateTime|2024-02-29T12:30:00.125",
      "xs:string|anything", "xs:anyURI|not checked", "xs:duration|not checked"})
  void valid(String valueType, String value) {
    assertEquals(Optional.empty(), XsdValues.problem(valueType, value));
  }

  /** Invalid values and the reason given. */
  @DisplayName("ungültige Werte")
  @ParameterizedTest(name = "{0} {1}")
  @CsvSource(delimiter = '|', value = {
      "xs:boolean|yes|not a valid xs:boolean", "xs:int|abc|not a valid xs:int",
      "xs:int|1.0|not a valid xs:int", "xs:int|2147483648|outside the range of xs:int",
      "xs:byte|-129|outside the range of xs:byte",
      "xs:unsignedInt|-1|outside the range of xs:unsignedInt",
      "xs:negativeInteger|0|outside the range of xs:negativeInteger",
      "xs:decimal|1e3|not a valid xs:decimal", "xs:double|1,5|not a valid xs:double",
      "xs:float|Infinity|not a valid xs:float", "xs:date|2023-02-29|not a valid xs:date (no such day)",
      "xs:date|29.02.2024|not a valid xs:date",
      "xs:dateTime|2024-02-29|not a valid xs:dateTime",
      "xs:dateTime|2024-13-01T00:00:00|not a valid xs:dateTime (no such day)"})
  void invalid(String valueType, String value, String reason) {
    assertEquals(Optional.of(reason), XsdValues.problem(valueType, value));
  }

  /** Numeric comparison across notations; non-numeric types and special values give none. */
  @DisplayName("Vergleich von Zahlen")
  @ParameterizedTest(name = "{0} {1} {2}")
  @CsvSource(delimiter = '|', value = {
      "xs:int|5|10|-1", "xs:double|1.5E2|150|0", "xs:decimal|' 2 '|1|1",
      "xs:string|5|10|", "xs:double|INF|1|"})
  void compare(String valueType, String a, String b, Integer expected) {
    assertEquals(Optional.ofNullable(expected), XsdValues.compare(valueType, a, b)
        .map(Integer::signum));
  }
}
