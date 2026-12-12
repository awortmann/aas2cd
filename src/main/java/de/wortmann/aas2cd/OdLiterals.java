package de.wortmann.aas2cd;

import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.CdEnum;
import de.wortmann.aas2cd.model.OdModel.Literal;
import de.wortmann.aas2cd.model.OdModel.Value;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Values of AAS data elements in the notation of OD4Development, by the type of the attribute
 * they belong to: numbers and booleans as literals, enum values as {@code Enum.CONSTANT},
 * everything else as string. Dates stay strings, because OD4Development has no date literals
 * ({@code 2022-01-01} would be a subtraction; date literals exist only in OD4Report).
 */
final class OdLiterals {

  /** Not instantiable: static methods only. */
  private OdLiterals() {
  }

  /**
   * A value in the notation of a type.
   *
   * @param cd the class diagram, for the constants of enums
   * @param type the attribute's innermost type ({@link #leafType})
   * @param raw the AAS value
   * @return the value, or empty if it does not fit the type
   */
  static Optional<Value> of(CdModel cd, String type, String raw) {
    return switch (type) {
      case "int" -> integral(raw, BigInteger.valueOf(Integer.MIN_VALUE),
          BigInteger.valueOf(Integer.MAX_VALUE)).map(Literal::new);
      case "long" -> integral(raw, BigInteger.valueOf(Long.MIN_VALUE),
          BigInteger.valueOf(Long.MAX_VALUE)).map(Literal::new);
      case "double" -> decimal(raw, v -> Double.isInfinite(v.doubleValue())).map(Literal::new);
      case "float" -> decimal(raw, v -> Float.isInfinite(v.floatValue())).map(Literal::new);
      case "boolean" -> bool(raw).map(Literal::new);
      case "String", "Date" -> Optional.of(quoted(raw));
      default -> enumConstant(cd, type, raw);
    };
  }

  /**
   * The type of the innermost values of an attribute, without {@code List<...>} and with
   * primitive types for boxed ones: {@code List<Double>} (in a list) yields {@code double}.
   *
   * @param a the attribute
   * @return the innermost type
   */
  static String leafType(Attribute a) {
    String type = a.baseType();
    while (type.startsWith("List<") && type.endsWith(">")) {
      type = type.substring("List<".length(), type.length() - 1);
    }
    return switch (type) {
      case "Integer" -> "int";
      case "Long" -> "long";
      case "Double" -> "double";
      case "Float" -> "float";
      case "Boolean" -> "boolean";
      default -> type;
    };
  }

  /**
   * A string literal.
   *
   * @param raw the text
   * @return the text as escaped string literal
   */
  static Literal quoted(String raw) {
    return new Literal(quotedText(raw));
  }

  /**
   * A map from strings to strings, e.g. {@code ["en" -> "Drill"]}.
   *
   * @param map the entries in output order
   * @return the literal
   */
  static Literal stringMap(Map<String, String> map) {
    return new Literal(map.entrySet().stream()
        .map(t -> quotedText(t.getKey()) + " -> " + quotedText(t.getValue()))
        .collect(Collectors.joining(", ", "[", "]")));
  }

  /**
   * A string literal with escaped quotes, backslashes and line breaks.
   *
   * @param raw the text
   * @return the text in double quotes
   */
  static String quotedText(String raw) {
    return "\"" + raw.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        .replace("\r", "") + "\"";
  }

  /**
   * An integral number in the notation of MontiCore literals, which know neither a leading
   * {@code +} nor exponents ({@code 2.5e1} becomes {@code 25}); empty if it is no whole number
   * or lies outside {@code [min, max]}, e.g. an {@code xs:unsignedLong} above the range of
   * {@code long}.
   */
  private static Optional<String> integral(String raw, BigInteger min, BigInteger max) {
    return parse(raw).flatMap(v -> {
      try {
        BigInteger value = v.toBigIntegerExact();
        return value.compareTo(min) < 0 || value.compareTo(max) > 0
            ? Optional.empty() : Optional.of(value.toString());
      } catch (ArithmeticException e) {
        return Optional.empty();
      }
    });
  }

  /**
   * A decimal number without exponent, e.g. {@code 1.5E2} becomes {@code 150}; empty if it is
   * no number or overflows the type ({@code overflows}).
   */
  private static Optional<String> decimal(String raw, Predicate<BigDecimal> overflows) {
    return parse(raw).filter(v -> !overflows.test(v)).map(BigDecimal::toPlainString);
  }

  /** The number, or empty if the text is none (also {@code NaN} and {@code INF}). */
  private static Optional<BigDecimal> parse(String raw) {
    try {
      return Optional.of(new BigDecimal(raw.strip()));
    } catch (NumberFormatException e) {
      return Optional.empty();
    }
  }

  /** {@code true} or {@code false}; AAS also writes {@code 1} and {@code 0}. */
  private static Optional<String> bool(String raw) {
    return switch (raw.strip().toLowerCase(Locale.ROOT)) {
      case "true", "1" -> Optional.of("true");
      case "false", "0" -> Optional.of("false");
      default -> Optional.empty();
    };
  }

  /** {@code Enum.CONSTANT} for a value of an enum, if the type is an enum with that value. */
  private static Optional<Value> enumConstant(CdModel cd, String enumName, String raw) {
    for (CdEnum en : cd.enums()) {
      if (en.name.equals(enumName)) {
        return en.constants().entrySet().stream().filter(c -> c.getValue().equals(raw))
            .findFirst().map(c -> new Literal(en.name + "." + c.getKey()));
      }
    }
    return Optional.empty();
  }
}
