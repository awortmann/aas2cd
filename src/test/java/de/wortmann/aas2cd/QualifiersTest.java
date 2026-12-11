package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertEquals;

import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.Stereotype;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * U2: unit tests of {@link Qualifiers}: multiplicities from cardinality qualifiers, allowed
 * values from FormChoices, and stereotypes from constraint and default qualifiers.
 */
@DisplayName("U2: Qualifiers")
class QualifiersTest {

  private static String qualified(String type, String value) {
    return "{'qualifiers': [{'type': '" + type + "', 'valueType': 'xs:string', 'value': '"
        + value + "'}]}";
  }

  /** All four SMT cardinalities, also under the older qualifier types. */
  @DisplayName("Kardinalität")
  @ParameterizedTest(name = "{0} = {1} -> {2}")
  @CsvSource({
      "SMT/Cardinality, One, ONE",
      "SMT/Cardinality, ZeroToOne, OPTIONAL",
      "SMT/Cardinality, ZeroToMany, MANY",
      "SMT/Cardinality, OneToMany, SOME",
      "Cardinality, ZeroToOne, OPTIONAL",
      "Multiplicity, OneToMany, SOME",
      "SMT/SMT/Cardinality, ZeroToMany, MANY"})
  void cardinality(String type, String value, Card expected) {
    assertEquals(expected, Qualifiers.cardinality(json(qualified(type, value)), Card.ONE));
  }

  /** Without a (known) cardinality the fallback applies. */
  @DisplayName("Kardinalität: Rückfallwert")
  @Test
  void cardinalityFallback() {
    assertEquals(Card.MANY, Qualifiers.cardinality(json("{}"), Card.MANY));
    assertEquals(Card.OPTIONAL,
        Qualifiers.cardinality(json(qualified("SMT/Cardinality", "Some")), Card.OPTIONAL));
    assertEquals(Card.ONE,
        Qualifiers.cardinality(json(qualified("SMT/AllowedValue", "a|b")), Card.ONE));
  }

  /** FormChoices: values separated by {@code ;}, stripped, without blanks and duplicates. */
  @DisplayName("FormChoices")
  @Test
  void formChoices() {
    assertEquals(Optional.of(List.of("Full", "OneDown", "OneUp")),
        Qualifiers.formChoices(json(qualified("FormChoices", "Full;OneDown;OneUp"))));
    assertEquals(Optional.of(List.of("a", "b")),
        Qualifiers.formChoices(json(qualified("SMT/FormChoices", " a ; ;b;a "))));
    assertEquals(Optional.empty(), Qualifiers.formChoices(json(qualified("FormChoices", " ; "))));
    assertEquals(Optional.empty(), Qualifiers.formChoices(json("{}")));
  }

  /**
   * SMT/AllowedValue: only a pattern of plain alternatives yields values, anchored or grouped
   * or not; any other regular-expression syntax, a single alternative, an empty alternative or
   * unbalanced parentheses yield nothing.
   */
  @DisplayName("AllowedValue als Alternativen")
  @ParameterizedTest(name = "{0}")
  @CsvSource(delimiter = ';', value = {
      "good|bad; good,bad",
      "^(good|bad)$; good,bad",
      "^(?:in progress|done|in progress)$; in progress,done",
      "(very high| low ); very high,low",
      "good; ",
      "^[a-z]+$; ",
      "a|b*; ",
      "a||b; ",
      "(a|b; ",
      "a.b|c; "})
  void allowedValueAlternatives(String pattern, String expected) {
    Optional<List<String>> values =
        Qualifiers.allowedValueAlternatives(json(qualified("SMT/AllowedValue", pattern)));
    assertEquals(expected == null ? Optional.empty()
        : Optional.of(List.of(expected.split(","))), values);
  }

  /** Other qualifiers than SMT/AllowedValue yield no alternatives. */
  @DisplayName("AllowedValue: nur dieser Qualifier")
  @Test
  void allowedValueOnlyFromItsQualifier() {
    assertEquals(Optional.empty(),
        Qualifiers.allowedValueAlternatives(json(qualified("FormChoices", "a|b"))));
    assertEquals(Optional.empty(), Qualifiers.allowedValueAlternatives(json("{}")));
  }

  /**
   * Constraint and default qualifiers become stereotypes in qualifier order; qualifiers of the
   * same type are joined, qualifiers without value become stereotypes without value, unknown
   * qualifiers are ignored.
   */
  @DisplayName("Stereotype")
  @Test
  void stereotypes() {
    String element = """
        {'qualifiers': [
          {'type': 'SMT/RequiredLang', 'value': 'en'},
          {'type': 'SMT/AllowedRange', 'value': '[0, 100]'},
          {'type': 'SMT/RequiredLang', 'value': 'de'},
          {'type': 'SMT/Cardinality', 'value': 'One'},
          {'type': 'SMT/EitherOr'},
          {'type': 'SMT/AccessMode', 'value': ' '},
          {'type': 'Unknown', 'value': 'x'}]}""";
    assertEquals(List.of(Stereotype.of("requiredLang", "en, de"),
        Stereotype.of("allowedRange", "[0, 100]"), Stereotype.of("eitherOr"),
        Stereotype.of("accessMode")), Qualifiers.stereotypes(json(element)));
    assertEquals(List.of(), Qualifiers.stereotypes(json("{}")));
  }
}
