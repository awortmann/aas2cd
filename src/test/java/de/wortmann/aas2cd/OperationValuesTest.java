package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U7: unit tests of {@link OperationValues}, the comment with the variable values of an
 * operation in an object diagram. T33 shows the comment in a whole object diagram.
 */
@DisplayName("U7: OperationValues")
class OperationValuesTest {

  private static String variable(String element) {
    return "{'value': " + element + "}";
  }

  private static String property(String idShort, String valueType, String value) {
    return "{'modelType': 'Property', 'idShort': '" + idShort + "', 'valueType': '" + valueType
        + "', 'value': '" + value + "'}";
  }

  /** Inputs, inoutputs and outputs; inoutputs on both sides; numbers and booleans unquoted. */
  @DisplayName("Ein-, Aus- und Ein-/Ausgaben")
  @Test
  void allKinds() {
    String op = "{'idShort': 'StartProgram', "
        + "'inputVariables': [" + variable(property("Program", "xs:string", "P1")) + ", "
        + variable(property("Speed", "xs:double", "1.5")) + "], "
        + "'inoutputVariables': [" + variable(property("Counter", "xs:int", "3")) + "], "
        + "'outputVariables': [" + variable(property("Accepted", "xs:boolean", "true")) + "]}";
    assertEquals("startProgram(program = \"P1\", speed = 1.5, counter = 3) : "
        + "accepted = true, counter = 3", OperationValues.call(json(op)));
  }

  /** Only inputs: no result part; only outputs: empty parentheses. */
  @DisplayName("Nur Ein- oder nur Ausgaben")
  @Test
  void oneSide() {
    assertEquals("reset(mode = \"hard\")", OperationValues.call(json("{'idShort': 'Reset', "
        + "'inputVariables': [" + variable(property("Mode", "xs:string", "hard")) + "]}")));
    assertEquals("status() : ok = false", OperationValues.call(json("{'idShort': 'Status', "
        + "'outputVariables': [" + variable(property("OK", "xs:boolean", "false")) + "]}")));
  }

  /** Variables without value are left out; without any value there is no comment. */
  @DisplayName("Ohne Werte")
  @Test
  void withoutValues() {
    assertEquals("", OperationValues.call(json("{'idShort': 'Reset'}")));
    String empty = "{'idShort': 'Run', 'inputVariables': [" + variable(
        "{'modelType': 'Property', 'idShort': 'Program', 'valueType': 'xs:string'}") + ", "
        + variable("{'modelType': 'MultiLanguageProperty', 'idShort': 'Note', 'value': []}")
        + ", " + variable("{'modelType': 'Range', 'idShort': 'Window', 'valueType': 'xs:int'}")
        + ", " + variable("{'modelType': 'SubmodelElementCollection', 'idShort': 'Job', "
        + "'value': [{'modelType': 'Property', 'idShort': 'Id', 'valueType': 'xs:string'}]}")
        + "]}";
    assertEquals("", OperationValues.call(json(empty)));
  }

  /**
   * Values of other element types: multi-language text (preferred language), file path, range
   * bounds, and {@code ...} for a collection with values.
   */
  @DisplayName("Andere Elementtypen")
  @Test
  void otherElements() {
    String op = "{'idShort': 'Plan', 'inputVariables': ["
        + variable("{'modelType': 'MultiLanguageProperty', 'idShort': 'Note', 'value': ["
            + "{'language': 'en', 'text': 'hello'}, {'language': 'de', 'text': 'hallo'}]}") + ", "
        + variable("{'modelType': 'File', 'idShort': 'Doc', 'value': 'a.pdf', "
            + "'contentType': 'application/pdf'}") + ", "
        + variable("{'modelType': 'Range', 'idShort': 'Window', 'valueType': 'xs:int', "
            + "'min': '8'}") + ", "
        + variable("{'modelType': 'SubmodelElementCollection', 'idShort': 'Job', 'value': ["
            + property("Id", "xs:string", "J1") + "]}") + "]}";
    assertEquals("plan(note = \"hello\", doc = \"a.pdf\", window = 8.., job = ...)",
        OperationValues.call(json(op)));
  }

  /** Line breaks and quotes in values are escaped, so that the comment stays one line. */
  @DisplayName("Sonderzeichen")
  @Test
  void escaping() {
    // value: a, line break, b "c" (JSON escapes, since TestJson turns ' into ")
    String value = "a\\nb \\u0022c\\u0022";
    assertEquals("say(text = \"a\\nb \\\"c\\\"\")", OperationValues.call(json(
        "{'idShort': 'Say', 'inputVariables': [" + variable(
            "{'modelType': 'Property', 'idShort': 'Text', 'valueType': 'xs:string', "
                + "'value': '" + value + "'}") + "]}")));
  }
}
