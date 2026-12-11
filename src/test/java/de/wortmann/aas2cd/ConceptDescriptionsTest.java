package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import de.wortmann.aas2cd.ConceptDescriptions.Concept;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U3: unit tests of {@link ConceptDescriptions}: the IEC 61360 information of concept
 * descriptions, found by semanticId and overridden by data specifications embedded in the
 * element.
 */
@DisplayName("U3: ConceptDescriptions")
class ConceptDescriptionsTest {

  /** An environment with a full IEC 61360 concept, a concept without IEC 61360, a duplicate. */
  private static final String ENVIRONMENT = """
      {'conceptDescriptions': [
        {'id': 'urn:cd:Depth', 'idShort': 'Depth', 'embeddedDataSpecifications': [
          {'dataSpecificationContent': {'modelType': 'DataSpecificationIec61360',
            'definition': [{'language': 'de', 'text': 'Tiefe'},
                           {'language': 'en', 'text': 'Depth   of\\n the hole'}],
            'unit': ' mm ', 'dataType': 'REAL_MEASURE', 'valueFormat': '',
            'preferredName': [{'language': 'de', 'text': 'Tiefe'},
                              {'language': 'en', 'text': 'Hole depth'}],
            'shortName': [{'language': 'en', 'text': 'Depth'}], 'symbol': ' d ',
            'levelType': {'min': true, 'nom': false, 'typ': false, 'max': true},
            'unitId': {'type': 'ExternalReference',
                       'keys': [{'type': 'GlobalReference', 'value': '0173-1#05-AAA480#003'}]},
            'valueList': {'valueReferencePairs': [
              {'value': 'low'}, {'value': ' high '}, {'value': 'low'}, {'value': ''}]}}}]},
        {'id': 'urn:cd:Plain', 'idShort': 'Plain'},
        {'id': 'urn:cd:Depth', 'idShort': 'Second'}]}""";

  private static ConceptDescriptions index() {
    ConceptDescriptions concepts = new ConceptDescriptions();
    concepts.addAll(json(ENVIRONMENT));
    return concepts;
  }

  private static String element(String semanticId, String embedded) {
    return "{'semanticId': {'type': 'ExternalReference', 'keys': [{'type': 'GlobalReference', "
        + "'value': '" + semanticId + "'}]}" + (embedded.isEmpty() ? "" : ", " + embedded) + "}";
  }

  /**
   * All fields of the concept by semanticId: English definition with collapsed whitespace,
   * stripped unit, unit id, data type, no value format (blank), distinct non-blank values,
   * English preferred and short name, stripped symbol, the set levels.
   */
  @DisplayName("Concept über die semanticId")
  @Test
  void conceptBySemanticId() {
    Concept depth = index().of(json(element("urn:cd:Depth", "")));
    assertEquals(new Concept(Optional.of("Depth"), Optional.of("Depth of the hole"),
        Optional.of("mm"), Optional.of("0173-1#05-AAA480#003"), Optional.of("REAL_MEASURE"),
        Optional.empty(), List.of("low", "high"), Optional.of("Hole depth"),
        Optional.of("Depth"), Optional.of("d"), Optional.of("min,max")), depth);
  }

  /** levelType lists the set levels in the order min, nom, typ, max; none set means empty. */
  @DisplayName("levelType")
  @Test
  void levelType() {
    ConceptDescriptions none = new ConceptDescriptions();
    String all = "'embeddedDataSpecifications': [{'dataSpecificationContent': {"
        + "'modelType': 'DataSpecificationIec61360', "
        + "'levelType': {'max': true, 'typ': true, 'nom': true, 'min': true}}}]";
    String unset = "'embeddedDataSpecifications': [{'dataSpecificationContent': {"
        + "'modelType': 'DataSpecificationIec61360', "
        + "'levelType': {'min': false, 'nom': false, 'typ': false, 'max': false}}}]";
    assertEquals(Optional.of("min,nom,typ,max"),
        none.of(json(element("x", all))).levelType());
    assertEquals(Optional.empty(), none.of(json(element("x", unset))).levelType());
  }

  /** The first description of an id wins; descriptions without IEC 61360 keep their idShort. */
  @DisplayName("idShort und doppelte ids")
  @Test
  void idShorts() {
    ConceptDescriptions concepts = index();
    assertEquals(Optional.of("Depth"), concepts.idShort("urn:cd:Depth"));
    assertEquals(Optional.of("Plain"), concepts.idShort("urn:cd:Plain"));
    assertEquals(Optional.empty(), concepts.idShort("urn:cd:Unknown"));
    Concept plain = concepts.of(json(element("urn:cd:Plain", "")));
    assertEquals(Optional.of("Plain"), plain.idShort());
    assertEquals(Optional.empty(), plain.unit());
  }

  /** Elements without (known) semanticId have no concept. */
  @DisplayName("Ohne Concept")
  @Test
  void noConcept() {
    assertSame(Concept.NONE, index().of(json("{}")));
    assertSame(Concept.NONE, index().of(json(element("urn:cd:Unknown", ""))));
  }

  /** An embedded data specification overrides the fields it has; the others remain. */
  @DisplayName("Eingebettete Data Specification hat Vorrang")
  @Test
  void embeddedOverrides() {
    String embedded = """
        'embeddedDataSpecifications': [{'dataSpecificationContent': {
          'modelType': 'DataSpecificationIec61360', 'unit': 'cm',
          'valueList': {'valueReferencePairs': [{'value': 'medium'}]}}}]""";
    Concept c = index().of(json(element("urn:cd:Depth", embedded)));
    assertEquals(Optional.of("cm"), c.unit());
    assertEquals(List.of("medium"), c.valueList());
    assertEquals(Optional.of("Depth of the hole"), c.definition());
    assertEquals(Optional.of("REAL_MEASURE"), c.dataType());
    assertEquals(Optional.of("Depth"), c.idShort());
  }

  /** The definition falls back to German, then to the first language. */
  @DisplayName("Sprache der Definition")
  @Test
  void definitionLanguage() {
    String german = """
        'embeddedDataSpecifications': [{'dataSpecificationContent': {
          'modelType': 'DataSpecificationIec61360',
          'definition': [{'language': 'fr', 'text': 'Profondeur'},
                         {'language': 'de', 'text': 'Tiefe'}]}}]""";
    String french = """
        'embeddedDataSpecifications': [{'dataSpecificationContent': {
          'modelType': 'DataSpecificationIec61360',
          'definition': [{'language': 'fr', 'text': 'Profondeur'}]}}]""";
    ConceptDescriptions none = new ConceptDescriptions();
    assertEquals(Optional.of("Tiefe"), none.of(json(element("x", german))).definition());
    assertEquals(Optional.of("Profondeur"), none.of(json(element("x", french))).definition());
  }
}
