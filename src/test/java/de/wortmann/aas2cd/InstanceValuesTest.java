package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * U8: unit tests of {@link InstanceValues}, which decides whether a submodel contributes to the
 * object diagram.
 */
@DisplayName("U8: InstanceValues")
class InstanceValuesTest {

  private static boolean anyValue(String elements) {
    return InstanceValues.anyValue(json(elements));
  }

  /** Each kind of value counts, also nested in collections, entities and lists. */
  @DisplayName("Werte")
  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {
      "[{'modelType': 'Property', 'value': '1'}]",
      "[{'modelType': 'File', 'value': 'a.pdf'}]",
      "[{'modelType': 'Blob', 'value': 'AAEC'}]",
      "[{'modelType': 'MultiLanguageProperty', 'value': [{'language': 'en', 'text': 'x'}]}]",
      "[{'modelType': 'Range', 'min': '0'}]",
      "[{'modelType': 'Range', 'max': '9'}]",
      "[{'modelType': 'BasicEventElement', 'direction': 'output', 'state': 'on'}]",
      "[{'modelType': 'Operation', 'idShort': 'Op', 'outputVariables': [{'value': "
          + "{'modelType': 'Property', 'idShort': 'Ok', 'valueType': 'xs:boolean', "
          + "'value': 'true'}}]}]",
      "[{'modelType': 'SubmodelElementCollection', 'value': "
          + "[{'modelType': 'Property', 'value': '1'}]}]",
      "[{'modelType': 'Entity', 'statements': [{'modelType': 'Property', 'value': '1'}]}]",
      "[{'modelType': 'SubmodelElementList', 'value': [{'modelType': 'SubmodelElementList', "
          + "'value': [{'modelType': 'Property', 'value': '1'}]}]}]"})
  void values(String elements) {
    assertTrue(anyValue(elements));
  }

  /** Empty data elements, empty containers, references and operations without values. */
  @DisplayName("Keine Werte")
  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {
      "[]",
      "[{'modelType': 'Property', 'valueType': 'xs:string'}]",
      "[{'modelType': 'Property', 'value': ''}]",
      "[{'modelType': 'MultiLanguageProperty', 'value': []}]",
      "[{'modelType': 'Range', 'valueType': 'xs:int'}]",
      "[{'modelType': 'Operation', 'idShort': 'Op'}]",
      "[{'modelType': 'ReferenceElement', 'value': {'type': 'ModelReference', 'keys': []}}]",
      "[{'modelType': 'SubmodelElementCollection', 'value': []}]",
      "[{'modelType': 'Entity', 'statements': []}]",
      "[{'modelType': 'SubmodelElementList', 'value': []}]"})
  void noValues(String elements) {
    assertFalse(anyValue(elements));
  }

  /** Instances (also without kind) with values count; templates never, also with values. */
  @DisplayName("Instanz oder Template")
  @Test
  void instanceOrTemplate() {
    String values = "'submodelElements': [{'modelType': 'Property', 'value': '1'}]";
    assertTrue(InstanceValues.isInstanceWithValues(json("{'kind': 'Instance', " + values + "}")));
    assertTrue(InstanceValues.isInstanceWithValues(json("{" + values + "}")));
    assertFalse(InstanceValues.isInstanceWithValues(json("{'kind': 'Template', " + values
        + "}")));
    assertFalse(InstanceValues.isInstanceWithValues(json("{'kind': 'Instance', "
        + "'submodelElements': []}")));
  }
}
