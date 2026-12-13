package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U23: unit tests of {@link InputChecker}, {@link InputSchema} and {@link InputFinding}: the
 * rules, the rewritten type choice of the schema, readable element paths and load errors.
 */
@DisplayName("U23: InputChecker")
class InputCheckerTest {

  /** Findings of a JSON environment written with single quotes, as rule and element. */
  private static List<String> findings(String environment) {
    String text = environment.replace('\'', '"');
    return InputChecker.check("in.json", text.getBytes(StandardCharsets.UTF_8), json(environment))
        .stream().map(f -> f.rule() + " " + f.element()).toList();
  }

  private static String submodel(String elements) {
    return "{'submodels': [{'modelType': 'Submodel', 'id': 'urn:sm', 'idShort': 'S', "
        + "'submodelElements': [" + elements + "]}]}";
  }

  /** A valid environment gives no finding; a one-letter idShort is valid (AASd-002). */
  @DisplayName("gültige Eingabe ohne Befund")
  @Test
  void valid() {
    assertEquals(List.of(), findings(submodel(
        "{'modelType': 'Property', 'idShort': 'X', 'valueType': 'xs:int', 'value': '5'}, "
            + "{'modelType': 'Range', 'idShort': 'R', 'valueType': 'xs:double', 'min': '1', "
            + "'max': '1'}")));
  }

  /** AASd-002: forms of idShorts, also of submodels and in collections. */
  @DisplayName("AASd-002: Form des idShort")
  @Test
  void idShortForm() {
    assertEquals(List.of("AASd-002 S/C/_x (idShort)", "AASd-002 S/C/a- (idShort)"),
        findings(submodel("{'modelType': 'SubmodelElementCollection', 'idShort': 'C', "
            + "'value': [{'modelType': 'Property', 'idShort': '_x', 'valueType': 'xs:string'}, "
            + "{'modelType': 'Property', 'idShort': 'a-', 'valueType': 'xs:string'}]}")));
  }

  /** AASd-022 among siblings, but not across levels; operation variables are checked, too. */
  @DisplayName("AASd-022 und Operationsvariablen")
  @Test
  void siblingsAndVariables() {
    assertEquals(List.of("AASd-022 S/A (idShort)", "value-type S/Op/In (value)"),
        findings(submodel(
            "{'modelType': 'Property', 'idShort': 'A', 'valueType': 'xs:string'}, "
            + "{'modelType': 'SubmodelElementCollection', 'idShort': 'C', 'value': ["
            + "{'modelType': 'Property', 'idShort': 'A', 'valueType': 'xs:string'}]}, "
            + "{'modelType': 'Property', 'idShort': 'A', 'valueType': 'xs:string'}, "
            + "{'modelType': 'Operation', 'idShort': 'Op', 'inputVariables': [{'value': "
            + "{'modelType': 'Property', 'idShort': 'In', 'valueType': 'xs:int', "
            + "'value': 'x'}}]}")));
  }

  /** AASd-108 and AASd-109 in lists, including the missing valueTypeListElement. */
  @DisplayName("AASd-108 und AASd-109")
  @Test
  void lists() {
    assertEquals(List.of("AASd-109 S/L[0] (valueType)", "AASd-108 S/L[1] (modelType)",
            "AASd-109 S/M"),
        findings(submodel("{'modelType': 'SubmodelElementList', 'idShort': 'L', "
            + "'typeValueListElement': 'Property', 'valueTypeListElement': 'xs:int', 'value': ["
            + "{'modelType': 'Property', 'valueType': 'xs:string', 'value': 'a'}, "
            + "{'modelType': 'Blob', 'contentType': 'text/plain'}]}, "
            + "{'modelType': 'SubmodelElementList', 'idShort': 'M', "
            + "'typeValueListElement': 'Range'}")));
  }

  /** Unknown cardinality values are warnings; known ones and other qualifiers are fine. */
  @DisplayName("Kardinalität")
  @Test
  void cardinality() {
    List<InputFinding> f = InputChecker.check("in.json", new byte[0], json(submodel(
        "{'modelType': 'Property', 'idShort': 'A', 'valueType': 'xs:string', 'qualifiers': ["
            + "{'type': 'Cardinality', 'valueType': 'xs:string', 'value': 'One'}, "
            + "{'type': 'Multiplicity', 'valueType': 'xs:string', 'value': '*'}, "
            + "{'type': 'SMT/ExampleValue', 'valueType': 'xs:string', 'value': '*'}]}")));
    assertEquals(1, f.size(), f::toString);
    assertEquals(InputFinding.Severity.WARNING, f.get(0).severity());
    assertEquals("/submodels/0/submodelElements/0/qualifiers/1/value", f.get(0).pointer());
  }

  /**
   * Empty strings: an empty text of a language string is a warning with the language, other
   * empty strings are errors with a readable message instead of the validator's.
   */
  @DisplayName("leere Texte und Zeichenketten")
  @Test
  void emptyStrings() {
    List<InputFinding> f = InputChecker.check("in.json", new byte[0], json(submodel(
        "{'modelType': 'MultiLanguageProperty', 'idShort': 'M', 'value': ["
            + "{'language': 'en', 'text': 'Fax'}, {'language': 'de', 'text': ''}]}, "
            + "{'modelType': 'Property', 'idShort': 'P', 'valueType': 'xs:string', "
            + "'description': [{'language': 'en', 'text': ''}]}, "
            + "{'modelType': 'ReferenceElement', 'idShort': 'R', 'value': {'type': "
            + "'ExternalReference', 'keys': [{'type': 'GlobalReference', 'value': ''}]}}")));
    assertEquals(List.of(
        "warning: in.json: S/M (value.text): empty text for language \"de\"; the metamodel "
            + "requires at least one character or no entry for this language [empty-text]",
        "warning: in.json: S/P (description.text): empty text for language \"en\"; the "
            + "metamodel requires at least one character or no entry for this language "
            + "[empty-text]",
        "error: in.json: S/R (value.keys.value): empty value; the metamodel requires at "
            + "least one character [schema]"),
        f.stream().map(InputFinding::toString).toList());
  }

  /** The type choice is checked by modelType: one finding per mistake, not one per type. */
  @DisplayName("Schema: eine Meldung je Fehler")
  @Test
  void schemaOnce() {
    assertEquals(List.of("schema S/P", "schema S/Q (valueType)", "schema S/T (modelType)"),
        findings(submodel("{'modelType': 'Property', 'idShort': 'P'}, "
            + "{'modelType': 'Property', 'idShort': 'Q', 'valueType': 'string'}, "
            + "{'modelType': 'Propertyy', 'idShort': 'T'}")));
  }

  /** The rewritten choice: modelType from the list, each type only under its own condition. */
  @DisplayName("Schema: Typauswahl über modelType")
  @Test
  void byModelType() {
    JsonNode choice = InputSchema.byModelType((ArrayNode) json(
        "[{'$ref': '#/definitions/Blob'}, {'$ref': '#/definitions/File'}]"));
    assertEquals(json("{'required': ['modelType'], 'properties': {'modelType': "
        + "{'enum': ['Blob', 'File']}}, 'allOf': ["
        + "{'if': {'properties': {'modelType': {'const': 'Blob'}}, 'required': ['modelType']}, "
        + "'then': {'$ref': '#/definitions/Blob'}}, "
        + "{'if': {'properties': {'modelType': {'const': 'File'}}, 'required': ['modelType']}, "
        + "'then': {'$ref': '#/definitions/File'}}]}"), choice);
  }

  /** Readable paths: idShorts, list items as [i], properties in parentheses. */
  @DisplayName("Elementpfade")
  @Test
  void elementPaths() {
    List<InputFinding> f = InputChecker.check("in.json", new byte[0], json(
        "{'submodels': [{'modelType': 'Submodel', 'id': 'urn:sm', 'idShort': 'S', "
            + "'submodelElements': [{'modelType': 'SubmodelElementList', 'idShort': 'L', "
            + "'typeValueListElement': 'SubmodelElementCollection', 'value': ["
            + "{'modelType': 'SubmodelElementCollection', 'value': [{'modelType': 'Property', "
            + "'idShort': 'V', 'valueType': 'xs:int', 'value': 'x'}]}]}]}]}"));
    assertEquals("S/L[0]/V (value)", f.get(0).element());
    assertEquals("value \"x\" is not a valid xs:int", f.get(0).message());
    assertEquals("error: in.json: S/L[0]/V (value): value \"x\" is not a valid xs:int "
        + "[value-type]", f.get(0).toString());
  }

  /** Load errors: JSON with position, AASX with the position in the message only. */
  @DisplayName("Ladefehler")
  @Test
  void loadErrors() {
    IOException json = new IOException("a.json: cannot read JSON: bad\n at line 2",
        new com.fasterxml.jackson.core.JsonParseException(null, "bad",
            new com.fasterxml.jackson.core.JsonLocation(null, 0, 2, 7)));
    InputFinding f = InputChecker.ofLoadError("a.json", json).orElseThrow();
    assertEquals("error: a.json:2:7: cannot read JSON: bad [syntax]", f.toString());
    InputFinding p = InputChecker.ofLoadError("p.aasx", json).orElseThrow();
    assertEquals(0, p.line());
    assertTrue(p.message().endsWith("(line 2, column 7 of the environment part)"), p::message);
    assertEquals(Optional.empty(), InputChecker.ofLoadError("x", new IOException("no position")));
  }
}
