package de.wortmann.aas2cd;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdEnum;
import de.wortmann.aas2cd.model.OdModel.Literal;
import de.wortmann.aas2cd.model.OdModel.Value;
import de.wortmann.aas2cd.model.TypeKey;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * U6: unit tests of {@link OdLiterals}, the notation of AAS values in object diagrams by the
 * type of their attribute.
 */
@DisplayName("U6: OdLiterals")
class OdLiteralsTest {

  /** A diagram with the enum {@code Priority} (VERY_HIGH = "Very high", LOW = "low"). */
  private static CdModel diagram() {
    CdModel cd = new CdModel("Values");
    CdEnum priority = cd.createEnum(TypeKey.builtin("Priority"), "Priority");
    priority.addConstant("VERY_HIGH", "Very high");
    priority.addConstant("LOW", "low");
    return cd;
  }

  /**
   * Values that fit their type: numbers without exponent and leading {@code +}, integers only
   * if exact, booleans also as {@code 1}/{@code 0}, strings and dates quoted, enum values as
   * constants by their original value.
   */
  @DisplayName("Passende Werte")
  @ParameterizedTest(name = "{0} {1} -> {2}")
  @CsvSource(delimiter = '|', value = {
      "int     | 42          | 42",
      "int     | +3          | 3",
      "long    | 2.0e3       | 2000",
      "int     | 2147483647  | 2147483647",
      "long    | 9223372036854775807  | 9223372036854775807",
      "long    | -9223372036854775808 | -9223372036854775808",
      "double  | -1.5e2      | -150",
      "int     | ' 7 '       | 7",
      "double  | 2.5e1       | 25",
      "double  | 0.000       | 0.000",
      "float   | -1.5        | -1.5",
      "boolean | TRUE        | true",
      "boolean | 1           | true",
      "boolean | ' false '   | false",
      "boolean | 0           | false",
      "String  | abc         | \"abc\"",
      "Date    | 2026-12-10  | \"2026-12-10\"",
      "Priority | Very high  | Priority.VERY_HIGH",
      "Priority | low        | Priority.LOW"})
  void fitting(String type, String raw, String expected) {
    assertEquals(Optional.of(new Literal(expected)), OdLiterals.of(diagram(), type, raw));
  }

  /**
   * Values that do not fit their type are left to the caller (kept as string, reported): also
   * integers outside the range of {@code int} or {@code long}, which {@code xs:unsignedLong} or
   * {@code xs:integer} allow, and {@code NaN}, infinities and overflows of {@code double} and
   * {@code float}.
   */
  @DisplayName("Nicht passende Werte")
  @ParameterizedTest(name = "{0} {1}")
  @CsvSource(delimiter = '|', value = {
      "int      | 2.5",
      "int      | 2147483648",
      "long     | 9223372036854775808",
      "long     | -9223372036854775809",
      "long     | 1234567890123456789012345678901234567890",
      "double   | NaN",
      "double   | INF",
      "double   | 1e400",
      "float    | 1e39",
      "float    | -INF",
      "int      | abc",
      "double   | 1,5",
      "boolean  | yes",
      "Priority | Very High",
      "Unknown  | x"})
  void notFitting(String type, String raw) {
    assertEquals(Optional.<Value>empty(), OdLiterals.of(diagram(), type, raw));
  }

  /** The innermost type: without lists and with primitive types for boxed ones. */
  @DisplayName("Innerster Typ")
  @ParameterizedTest(name = "{0} {1} -> {2}")
  @CsvSource({
      "double, ONE, double",
      "double, MANY, double",
      "List<Double>, MANY, double",
      "List<List<Integer>>, MANY, int",
      "List<Long>, ONE, long",
      "List<Float>, ONE, float",
      "List<Boolean>, ONE, boolean",
      "List<Point>, MANY, Point",
      "MultiLanguageText, OPTIONAL, MultiLanguageText"})
  void leafType(String baseType, Card card, String expected) {
    assertEquals(expected, OdLiterals.leafType(new Attribute("a", baseType, card)));
  }

  /** Strings are escaped: quotes, backslashes, line breaks; carriage returns are dropped. */
  @DisplayName("Zeichenketten")
  @Test
  void quoted() {
    assertEquals("\"Say \\\"hi\\\"\"", OdLiterals.quotedText("Say \"hi\""));
    assertEquals("\"C:\\\\temp\"", OdLiterals.quotedText("C:\\temp"));
    assertEquals("\"a\\nb\"", OdLiterals.quotedText("a\r\nb"));
    assertEquals(new Literal("\"\""), OdLiterals.quoted(""));
  }
}
