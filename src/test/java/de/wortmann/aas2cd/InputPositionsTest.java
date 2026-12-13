package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertEquals;

import de.wortmann.aas2cd.InputPositions.Position;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U22: unit tests of {@link InputPositions}, which maps JSON pointers into the environment to
 * lines and columns of a JSON or XML file.
 */
@DisplayName("U22: InputPositions")
class InputPositionsTest {

  private static byte[] bytes(String s) {
    return s.getBytes(StandardCharsets.UTF_8);
  }

  /** JSON: properties at their name, array items at their start, unknown at the ancestor. */
  @DisplayName("JSON: Eigenschaft, Listenelement, Vorfahr")
  @Test
  void jsonPositions() {
    InputPositions p = InputPositions.json(bytes("{\n"
        + "  \"submodels\": [\n"
        + "    {\"idShort\": \"A\",\n"
        + "     \"submodelElements\": [ {\"value\": \"1\"}, {\"value\": \"2\"} ]}\n"
        + "  ]\n}\n"));
    assertEquals(Optional.of(new Position(2, 3)), p.of("/submodels"));
    assertEquals(Optional.of(new Position(3, 5)), p.of("/submodels/0"));
    assertEquals(Optional.of(new Position(3, 6)), p.of("/submodels/0/idShort"));
    assertEquals(Optional.of(new Position(4, 45)), p.of("/submodels/0/submodelElements/1/value"));
    assertEquals(Optional.of(new Position(4, 44)), p.of("/submodels/0/submodelElements/1/kind"));
    assertEquals(Optional.of(new Position(1, 1)), p.of(""));
  }

  /**
   * Broken JSON keeps the positions before the error: the property whose colon is missing is
   * not read, so its pointer falls back to the enclosing object. No JSON at all gives none.
   */
  @DisplayName("JSON: fehlerhafte Eingabe")
  @Test
  void brokenJson() {
    InputPositions p = InputPositions.json(bytes("{\"submodels\": [ {\"idShort\" \"A\"} ]}"));
    assertEquals(Optional.of(new Position(1, 17)), p.of("/submodels/0/idShort"));
    assertEquals(Optional.empty(), InputPositions.json(bytes("<xml/>")).of("/submodels"));
  }

  /**
   * XML: elements named like JSON properties step into them, items of arrays count up, type
   * elements such as {@code property} or {@code dataSpecificationIec61360} are transparent.
   */
  @DisplayName("XML: parallel zum JSON-Baum")
  @Test
  void xmlPositions() {
    String xml = "<environment xmlns=\"https://admin-shell.io/aas/3/0\">\n"
        + "<submodels>\n"
        + "<submodel><idShort>A</idShort>\n"
        + "<submodelElements>\n"
        + "<property><idShort>P</idShort><value>1</value></property>\n"
        + "<property><idShort>Q</idShort>\n"
        + "<value>2</value></property>\n"
        + "</submodelElements></submodel>\n"
        + "</submodels></environment>\n";
    InputPositions p = InputPositions.xml(bytes(xml), json("{'submodels': [{'idShort': 'A', "
        + "'submodelElements': [{'idShort': 'P', 'value': '1'}, "
        + "{'idShort': 'Q', 'value': '2'}]}]}"));
    assertEquals(3, p.of("/submodels/0/idShort").orElseThrow().line());
    assertEquals(5, p.of("/submodels/0/submodelElements/0/value").orElseThrow().line());
    assertEquals(6, p.of("/submodels/0/submodelElements/1").orElseThrow().line());
    assertEquals(7, p.of("/submodels/0/submodelElements/1/value").orElseThrow().line());
  }

  /** XML with a DOCTYPE is not parsed (no external entities); AASX has no positions. */
  @DisplayName("XML mit DOCTYPE, AASX")
  @Test
  void noPositions() {
    String xml = "<!DOCTYPE environment [<!ENTITY x SYSTEM \"file:///etc/passwd\">]>"
        + "<environment><submodels/></environment>";
    assertEquals(Optional.empty(),
        InputPositions.xml(bytes(xml), json("{'submodels': []}")).of("/submodels"));
    assertEquals(Optional.empty(), InputPositions.NONE.of("/submodels/0"));
  }
}
