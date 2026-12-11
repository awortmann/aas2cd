package de.wortmann.aas2cd;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Rules for turning AAS idShorts and values into CD4Code identifiers.
 *
 * <ul>
 *   <li>types (classes, enums, the diagram) are UpperCamelCase,</li>
 *   <li>members (attributes, roles, methods, parameters) are lowerCamelCase,</li>
 *   <li>enum constants are UPPER_SNAKE_CASE,</li>
 *   <li>keywords and built-in type names get a trailing underscore,</li>
 *   <li>IDTA counter placeholders ({@code {00}}, {@code __00__}) are removed.</li>
 * </ul>
 */
final class Naming {

  /** Words that must not be used as identifiers in CD4Code or in generated Java code. */
  private static final Set<String> RESERVED = Set.of(
      // CD4Code / UML/P keywords
      "classdiagram", "class", "interface", "enum", "abstract", "association", "composition",
      "package", "import", "extends", "implements", "ordered", "derived", "final", "static",
      "private", "protected", "public", "readonly", "true", "false", "null",
      // Java keywords and literals that would clash in generated code
      "boolean", "byte", "char", "short", "int", "long", "float", "double", "void", "new",
      "this", "super", "return", "if", "else", "for", "while", "do", "switch", "case",
      "default", "break", "continue", "try", "catch", "finally", "throw", "throws", "const",
      "goto", "instanceof", "native", "synchronized", "transient", "volatile", "strictfp",
      "assert", "record", "var", "yield", "sealed", "permits",
      // built-in type names that would shadow types
      "String", "Object", "List", "Optional", "Map", "Set", "Date", "Integer", "Long",
      "Double", "Float", "Boolean");

  /** Irregular English plurals that occur in list idShorts. */
  private static final Map<String, String> IRREGULAR_PLURALS = Map.of(
      "axes", "axis", "children", "child", "indices", "index", "vertices", "vertex",
      "matrices", "matrix", "people", "person", "data", "datum", "criteria", "criterion");

  /** Prefix of identifiers whose idShort starts with a digit. */
  private static final String NUMBER_PREFIX = "N";

  /** Not instantiable: static methods only. */
  private Naming() {}

  /**
   * Identifier for a type: {@code milling-machine} becomes {@code MillingMachine}.
   *
   * @param raw an idShort or file name
   * @return the type identifier
   */
  static String typeName(String raw) {
    return identifier(raw, true);
  }

  /**
   * Identifier for a member: {@code URIOfTheProduct} becomes {@code uriOfTheProduct}.
   *
   * @param raw an idShort
   * @return the member identifier
   */
  static String memberName(String raw) {
    return identifier(raw, false);
  }

  /**
   * Converts an idShort into a CD4Code identifier, UpperCamelCase for types and lowerCamelCase
   * otherwise. Characters that are not allowed in identifiers separate words. CD4Code requires
   * type names to start with an upper-case letter and member names with a lower-case letter, so
   * leading underscores are dropped and a name that starts with a digit gets the prefix
   * {@code N} or {@code n}: {@code 221-412} becomes {@code N221_412} or {@code n221_412}.
   *
   * @param raw an idShort, may be null or blank
   * @param type true for a type name, false for a member name
   * @return a valid identifier that is no keyword
   */
  static String identifier(String raw, boolean type) {
    String s = raw == null || raw.isBlank() ? "" : camelJoin(stripPlaceholder(raw));
    s = s.replaceFirst("^_+", "");
    if (s.isEmpty()) {
      s = "Element";
    } else if (!Character.isLetter(s.charAt(0))) {
      s = NUMBER_PREFIX + s;
    }
    s = type ? Character.toUpperCase(s.charAt(0)) + s.substring(1) : decapitalize(s);
    return RESERVED.contains(s) ? s + "_" : s;
  }

  /**
   * Enum constant for a value: {@code Very high} becomes {@code VERY_HIGH}, {@code OneDown}
   * becomes {@code ONE_DOWN}, {@code 5} becomes {@code _5}.
   *
   * @param value an allowed value
   * @return the constant name
   */
  static String enumConstant(String value) {
    String spaced = value.strip()
        .replaceAll("([a-z0-9])([A-Z])", "$1_$2")      // camel case boundaries
        .replaceAll("([A-Z]+)([A-Z][a-z])", "$1_$2");   // acronym followed by a word
    String s = spaced.replaceAll("[^A-Za-z0-9]+", "_").replaceAll("^_+|_+$", "")
        .toUpperCase(Locale.ROOT);
    if (s.isEmpty()) {
      return "EMPTY";
    }
    return Character.isDigit(s.charAt(0)) ? "_" + s : s;
  }

  /**
   * Type name taken from the last segment of a semanticId, e.g. {@code Point} from
   * {@code urn:example:cd:Point} or {@code https://example.org/Point}. Empty if that segment is no
   * identifier, as in versioned IRIs ({@code .../Node/1/0}) or IRDIs
   * ({@code 0173-1#02-AAO677#002}).
   *
   * @param semanticId a semanticId
   * @return the last segment, if it is an identifier
   */
  static Optional<String> nameFromSemanticId(String semanticId) {
    String last = semanticId.replaceAll("^.*[/:#]", "");
    return last.matches("[A-Za-z][A-Za-z0-9_]*") ? Optional.of(last) : Optional.empty();
  }

  /**
   * IDTA templates mark repeatable elements with {@code {00}} or {@code __00__}.
   *
   * @param idShort an idShort
   * @return the idShort without counter placeholders
   */
  static String stripPlaceholder(String idShort) {
    String s = idShort.replaceAll("\\{\\d+\\}|__\\d+__", "");
    return s.isEmpty() ? idShort : s;
  }

  /**
   * Joins the words of a name in camel case: {@code milling-machine} becomes
   * {@code millingMachine}; numeric words keep a separator: {@code nameplate-3-0} becomes
   * {@code nameplate_3_0}.
   */
  private static String camelJoin(String raw) {
    StringBuilder b = new StringBuilder();
    for (String part : raw.split("[^A-Za-z0-9_]+")) {
      if (part.isEmpty()) {
        continue;
      }
      if (b.length() == 0) {
        b.append(part);
      } else if (Character.isLetter(part.charAt(0))) {
        b.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
      } else {
        b.append('_').append(part);
      }
    }
    return b.length() == 0 ? "Element" : b.toString();
  }

  /**
   * Lowercases the leading capital or acronym: {@code URIOfTheProduct} becomes
   * {@code uriOfTheProduct}, {@code ID} becomes {@code id}, {@code ManufacturerName} becomes
   * {@code manufacturerName}.
   *
   * @param s an identifier
   * @return the identifier starting in lower case
   */
  static String decapitalize(String s) {
    int upper = 0;
    while (upper < s.length() && Character.isUpperCase(s.charAt(upper))) {
      upper++;
    }
    if (upper == 0) {
      return s;
    }
    if (upper == 1 || upper == s.length()) {
      return s.substring(0, upper).toLowerCase(Locale.ROOT) + s.substring(upper);
    }
    // keep the last capital of an acronym if it starts the next word (URIOf -> uriOf)
    boolean nextIsLower = Character.isLowerCase(s.charAt(upper));
    int cut = nextIsLower ? upper - 1 : upper;
    return s.substring(0, cut).toLowerCase(Locale.ROOT) + s.substring(cut);
  }

  /** Suffix rules for {@link #singular}, tried in order: plural suffix, singular suffix. */
  private static final List<Map.Entry<String, String>> SUFFIX_RULES = List.of(
      Map.entry("ies", "y"),       // Properties -> Property
      Map.entry("sses", "ss"),     // Addresses -> Address
      Map.entry("ches", "ch"),     // Matches -> Match
      Map.entry("shes", "sh"),     // Meshes -> Mesh
      Map.entry("xes", "x"),       // Boxes -> Box
      Map.entry("ss", "ss"),       // Class stays Class (no plural)
      Map.entry("s", ""));         // Markings -> Marking

  /**
   * Naive English singular of a list idShort, used to name the class of its elements: first the
   * irregular plurals, then the suffix rules; without a matching rule {@code Item} is appended.
   * An irregular plural counts only as a whole word, also as the last word of a camel-case name
   * ({@code SubAxes} becomes {@code SubAxis}, but {@code Taxes} becomes {@code Tax}).
   *
   * @param plural an idShort, may be null
   * @return the singular, or {@code <plural>Item} if no rule applies
   */
  static String singular(String plural) {
    if (plural == null || plural.isEmpty()) {
      return "Item";
    }
    String lower = plural.toLowerCase(Locale.ROOT);
    for (Map.Entry<String, String> irregular : IRREGULAR_PLURALS.entrySet()) {
      int start = plural.length() - irregular.getKey().length();
      if (lower.endsWith(irregular.getKey()) && startsWord(plural, start)) {
        String stem = plural.substring(0, start);
        String sing = irregular.getValue();
        boolean upper = Character.isUpperCase(plural.charAt(stem.length()));
        return stem + (upper ? Character.toUpperCase(sing.charAt(0)) + sing.substring(1) : sing);
      }
    }
    for (Map.Entry<String, String> rule : SUFFIX_RULES) {
      String suffix = rule.getKey();
      if (lower.endsWith(suffix) && plural.length() > suffix.length()) {
        return suffix.equals(rule.getValue()) ? plural + "Item"
            : plural.substring(0, plural.length() - suffix.length()) + rule.getValue();
      }
    }
    return plural + "Item";
  }

  /** Whether a word starts at {@code index}: at the start, after a non-letter, or in capitals. */
  private static boolean startsWord(String s, int index) {
    return index == 0 || Character.isUpperCase(s.charAt(index))
        || !Character.isLetter(s.charAt(index - 1));
  }
}
