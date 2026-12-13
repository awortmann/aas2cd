package de.wortmann.aas2cd;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Whether a value is valid for its XML Schema data type ({@code valueType} of a Property or
 * Range). Checked are the types whose lexical space aas2cd relies on: booleans, numbers, dates
 * and date-times. Other types, such as {@code xs:string}, {@code xs:anyURI} or
 * {@code xs:duration}, accept every value here.
 */
final class XsdValues {

  /** Bounds of the integer types; {@code null} for an open end. */
  private record Bounds(BigInteger min, BigInteger max) {
    boolean contains(BigInteger v) {
      return (min == null || v.compareTo(min) >= 0) && (max == null || v.compareTo(max) <= 0);
    }
  }

  private static final Map<String, Bounds> INTEGERS = Map.ofEntries(
      Map.entry("xs:integer", new Bounds(null, null)),
      Map.entry("xs:long", bounds(Long.MIN_VALUE, Long.MAX_VALUE)),
      Map.entry("xs:int", bounds(Integer.MIN_VALUE, Integer.MAX_VALUE)),
      Map.entry("xs:short", bounds(Short.MIN_VALUE, Short.MAX_VALUE)),
      Map.entry("xs:byte", bounds(Byte.MIN_VALUE, Byte.MAX_VALUE)),
      Map.entry("xs:nonNegativeInteger", new Bounds(BigInteger.ZERO, null)),
      Map.entry("xs:positiveInteger", new Bounds(BigInteger.ONE, null)),
      Map.entry("xs:nonPositiveInteger", new Bounds(null, BigInteger.ZERO)),
      Map.entry("xs:negativeInteger", new Bounds(null, BigInteger.ONE.negate())),
      Map.entry("xs:unsignedLong", new Bounds(BigInteger.ZERO,
          BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE))),
      Map.entry("xs:unsignedInt", bounds(0, 4_294_967_295L)),
      Map.entry("xs:unsignedShort", bounds(0, 65_535)),
      Map.entry("xs:unsignedByte", bounds(0, 255)));

  private static final Pattern INTEGER = Pattern.compile("[+-]?\\d+");
  private static final Pattern DECIMAL = Pattern.compile("[+-]?(\\d+(\\.\\d*)?|\\.\\d+)");
  private static final Pattern FLOAT =
      Pattern.compile("[+-]?(\\d+(\\.\\d*)?|\\.\\d+)([eE][+-]?\\d+)?|[+-]?INF|NaN");
  private static final String ZONE = "(Z|[+-]\\d{2}:\\d{2})?";
  private static final Pattern DATE = Pattern.compile("(-?\\d{4,})-(\\d{2})-(\\d{2})" + ZONE);
  private static final Pattern DATE_TIME = Pattern.compile(
      "(-?\\d{4,})-(\\d{2})-(\\d{2})T(\\d{2}):(\\d{2}):(\\d{2})(\\.\\d+)?" + ZONE);

  /** Not instantiable: static methods only. */
  private XsdValues() {}

  private static Bounds bounds(long min, long max) {
    return new Bounds(BigInteger.valueOf(min), BigInteger.valueOf(max));
  }

  /**
   * Why a value is not valid for its type.
   *
   * @param valueType the data type, e.g. {@code xs:int}
   * @param raw the value as written in the input
   * @return the reason, e.g. {@code outside the range of xs:byte}; empty if the value is valid
   *     or the type is not checked
   */
  static Optional<String> problem(String valueType, String raw) {
    // these types collapse whitespace, so surrounding blanks are allowed
    String value = raw.strip();
    if (INTEGERS.containsKey(valueType)) {
      return integerProblem(valueType, value);
    }
    return switch (valueType) {
      case "xs:boolean" -> matches(value.matches("true|false|1|0"), valueType);
      case "xs:decimal" -> matches(DECIMAL.matcher(value).matches(), valueType);
      case "xs:double", "xs:float" -> matches(FLOAT.matcher(value).matches(), valueType);
      case "xs:date" -> dateProblem(DATE.matcher(value), valueType);
      case "xs:dateTime" -> dateProblem(DATE_TIME.matcher(value), valueType);
      default -> Optional.empty();
    };
  }

  private static Optional<String> matches(boolean valid, String valueType) {
    return valid ? Optional.empty() : Optional.of("not a valid " + valueType);
  }

  private static Optional<String> integerProblem(String valueType, String value) {
    if (!INTEGER.matcher(value).matches()) {
      return Optional.of("not a valid " + valueType);
    }
    return INTEGERS.get(valueType).contains(new BigInteger(value))
        ? Optional.empty() : Optional.of("outside the range of " + valueType);
  }

  /** A date or date-time: the pattern, then whether the day exists, e.g. no 2023-02-30. */
  private static Optional<String> dateProblem(Matcher m, String valueType) {
    if (!m.matches()) {
      return Optional.of("not a valid " + valueType);
    }
    try {
      LocalDate.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
          Integer.parseInt(m.group(3)));
      return Optional.empty();
    } catch (DateTimeException | NumberFormatException e) {
      return Optional.of("not a valid " + valueType + " (no such day)");
    }
  }

  /**
   * Compares two values of a numeric type.
   *
   * @param valueType the data type
   * @param a the first value
   * @param b the second value
   * @return negative, zero or positive as for {@link Comparable}; empty if the type is not
   *     numeric or a value is no finite number
   */
  static Optional<Integer> compare(String valueType, String a, String b) {
    boolean numeric = INTEGERS.containsKey(valueType)
        || "xs:decimal".equals(valueType) || "xs:double".equals(valueType)
        || "xs:float".equals(valueType);
    if (!numeric) {
      return Optional.empty();
    }
    try {
      return Optional.of(new BigDecimal(a.strip()).compareTo(new BigDecimal(b.strip())));
    } catch (NumberFormatException e) {
      return Optional.empty();
    }
  }
}
