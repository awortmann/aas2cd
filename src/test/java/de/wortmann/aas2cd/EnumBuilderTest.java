package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.CdEnum;
import de.wortmann.aas2cd.model.TypeKey;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U14: unit tests of {@link EnumBuilder}: which properties get an enum, where the values come
 * from, how constants are named, and how value lists are merged into one enum.
 */
@DisplayName("U14: EnumBuilder")
class EnumBuilderTest {

  private CdModel cd;
  private TranslationContext ctx;
  private EnumBuilder enums;

  /** A context with the concept {@code urn:cd:Level} whose IEC 61360 value list is low/high. */
  @BeforeEach
  void setUp() {
    cd = new CdModel("Enums");
    ctx = new TranslationContext(AasToCdTranslator.Options.defaults(), cd);
    ctx.concepts().addAll(json("""
        {'conceptDescriptions': [{'id': 'urn:cd:Level', 'idShort': 'Level',
          'embeddedDataSpecifications': [{'dataSpecificationContent': {
            'modelType': 'DataSpecificationIec61360',
            'valueList': {'valueReferencePairs': [{'value': 'low'}, {'value': 'high'}]}}}]}]}
        """));
    enums = new EnumBuilder(ctx);
  }

  private static JsonNode property(String semanticId, String formChoices) {
    String sem = semanticId == null ? "" : "'semanticId': {'type': 'ExternalReference', "
        + "'keys': [{'type': 'GlobalReference', 'value': '" + semanticId + "'}]}, ";
    String q = formChoices == null ? "" : "'qualifiers': [{'type': 'FormChoices', "
        + "'valueType': 'xs:string', 'value': '" + formChoices + "'}], ";
    return json("{" + sem + q + "'modelType': 'Property'}");
  }

  private Optional<CdEnum> enumFor(JsonNode p, String idShort, String valueType, String path) {
    return enums.enumFor(p, idShort, valueType, path, "Machine");
  }

  /** FormChoices become constants; original values that differ are kept as comments. */
  @DisplayName("FormChoices")
  @Test
  void formChoices() {
    CdEnum en = enumFor(property(null, "Full;OneDown;OneUp"), "Form", "xs:string", "sm|Form")
        .orElseThrow();
    assertEquals("Form", en.name);
    assertEquals(Map.of("FULL", "Full", "ONE_DOWN", "OneDown", "ONE_UP", "OneUp"),
        en.constants());
    assertEquals(List.of("FULL", "ONE_DOWN", "ONE_UP"), List.copyOf(en.constants().keySet()));
    assertEquals(List.of("values of Form (FormChoices)", "FULL = \"Full\"",
        "ONE_DOWN = \"OneDown\"", "ONE_UP = \"OneUp\""), en.comments);
  }

  /** The IEC 61360 value list of the concept takes precedence over FormChoices. */
  @DisplayName("IEC-61360-Werteliste hat Vorrang")
  @Test
  void conceptFirst() {
    CdEnum en = enumFor(property("urn:cd:Level", "a;b"), "Level", "xs:string", "sm|Level")
        .orElseThrow();
    assertEquals(List.of("LOW", "HIGH"), List.copyOf(en.constants().keySet()));
    assertEquals("values of Level (IEC 61360 value list)", en.comments.get(0));
  }

  /** Booleans and properties without allowed values get no enum. */
  @DisplayName("Kein Enum")
  @Test
  void noEnum() {
    assertEquals(Optional.empty(), enumFor(property(null, "true;false"), "Flag", "xs:boolean",
        "sm|Flag"));
    assertEquals(Optional.empty(), enumFor(property(null, null), "Plain", "xs:string",
        "sm|Plain"));
    assertTrue(cd.enums().isEmpty());
  }

  /** Values with the same constant name are numbered; an equal value is not added twice. */
  @DisplayName("Gleichnamige Konstanten")
  @Test
  void collisions() {
    CdEnum en = enumFor(property(null, "a b;a-b;A B;a b"), "Mode", "xs:string", "sm|Mode")
        .orElseThrow();
    assertEquals(Map.of("A_B", "a b", "A_B_2", "a-b", "A_B_3", "A B"), en.constants());
  }

  /**
   * Properties with the same semanticId share one enum, named after the first; their values are
   * merged. Without semanticId the element path identifies the enum.
   */
  @DisplayName("Zusammenführen")
  @Test
  void merge() {
    CdEnum first = enumFor(property("urn:cd:State", "on;off"), "State", "xs:string",
        "sm|A|State").orElseThrow();
    CdEnum second = enumFor(property("urn:cd:State", "off;error"), "Status", "xs:string",
        "sm|B|Status").orElseThrow();
    assertSame(first, second);
    assertEquals("State", first.name);
    assertEquals(List.of("ON", "OFF", "ERROR"), List.copyOf(first.constants().keySet()));
    assertEquals(1, first.comments.stream().filter(c -> c.startsWith("values of")).count());

    CdEnum a = enumFor(property(null, "x"), "Kind", "xs:string", "sm|A|Kind").orElseThrow();
    CdEnum b = enumFor(property(null, "y"), "Kind", "xs:string", "sm|B|Kind").orElseThrow();
    assertNotSame(a, b);
    assertEquals(List.of("Kind", "MachineKind"), List.of(a.name, b.name));
  }

  /** An enum whose name is taken by a class gets the owner's name as prefix. */
  @DisplayName("Namenskonflikt mit einer Klasse")
  @Test
  void nameClash() {
    cd.createClass(TypeKey.builtin("Mode"), "Mode");
    assertEquals("MachineMode",
        enumFor(property(null, "a;b"), "Mode", "xs:string", "sm|Mode").orElseThrow().name);
  }
}
