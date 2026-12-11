package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.CdModel.Stereotype;
import de.wortmann.aas2cd.model.OdModel;
import de.wortmann.aas2cd.model.OdModel.Literal;
import de.wortmann.aas2cd.model.OdModel.ObjectValue;
import de.wortmann.aas2cd.model.OdModel.OdAttribute;
import de.wortmann.aas2cd.model.OdModel.OdObject;
import de.wortmann.aas2cd.model.OdModel.Value;
import de.wortmann.aas2cd.model.TypeKey;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U10: unit tests of {@link OdContext}: object names, objects by element path, matching of
 * elements to attributes and compositions, and setting values with their notes.
 */
@DisplayName("U10: OdContext")
class OdContextTest {

  private CdClass machine;
  private CdClass axis;
  private OdContext ctx;

  /**
   * Class diagram: {@code Machine} with {@code name: String}, {@code serial: String}
   * (semanticId {@code urn:cd:Serial}), {@code speed: double}, {@code state: MultiLanguageText},
   * and the compositions {@code axes} to {@code Axis} (semanticId {@code urn:cd:Axis}) and
   * {@code spindle} to {@code Spindle}.
   */
  @BeforeEach
  void setUp() {
    CdModel cd = new CdModel("Machine");
    machine = cd.createClass(TypeKey.builtin("Machine"), "Machine");
    axis = cd.createClass(TypeKey.semantic("urn:cd:Axis"), "Axis");
    CdClass spindle = cd.createClass(TypeKey.builtin("Spindle"), "Spindle");
    CdClass text = cd.createClass(TypeKey.builtin("MultiLanguageText"), "MultiLanguageText");
    text.attributes.put("texts", new Attribute("texts", "Map<String, String>", Card.ONE));
    machine.attributes.put("name", new Attribute("name", "String", Card.ONE));
    Attribute serial = new Attribute("serial", "String", Card.OPTIONAL);
    serial.addStereotype(Stereotype.of("semanticId", "urn:cd:Serial"));
    machine.attributes.put("serial", serial);
    machine.attributes.put("speed", new Attribute("speed", "double", Card.ONE));
    machine.attributes.put("state", new Attribute("state", "MultiLanguageText", Card.OPTIONAL));
    cd.addAssociation(Association.composition(machine, axis, "axes", Card.MANY));
    cd.addAssociation(Association.composition(machine, spindle, "spindle", Card.ONE));
    ctx = new OdContext(cd, new OdModel("MachineInstances", "instances", "Machine"));
  }

  private List<String> notes() {
    return ctx.od().warnings;
  }

  /** Objects are added to the diagram under unique names derived from the idShort. */
  @DisplayName("Eindeutige Objektnamen")
  @Test
  void objectNames() {
    OdObject a = ctx.object("Axis", axis);
    OdObject b = ctx.object("Axis", axis);
    OdObject c = ctx.object("axis-2", axis);
    // numbered on a clash; "axis-2" is "axis_2" by the naming rules and needs no number
    assertEquals(List.of("axis", "axis2", "axis_2"), List.of(a.name, b.name, c.name));
    assertEquals(List.of(a, b, c), ctx.od().objects);
    assertEquals("x_0_1", ctx.uniqueName("x_0_1"));
    assertEquals("x_0_12", ctx.uniqueName("x_0_1"));
  }

  /** Objects are found by the element path they were registered under. */
  @DisplayName("Objekte je Elementpfad")
  @Test
  void register() {
    OdObject a = ctx.object("Axis", axis);
    ctx.register("sm|Axes|0", a);
    assertSame(a, ctx.objectAt("sm|Axes|0").orElseThrow());
    assertEquals(Optional.empty(), ctx.objectAt("sm|Axes|1"));
  }

  /** Attributes by name, else by semanticId; neither: empty and a note. */
  @DisplayName("Attribut über Name oder semanticId")
  @Test
  void attributeMatching() {
    OdObject m = ctx.object("Machine", machine);
    assertEquals("name", ctx.attribute(m, json("{}"), "Name").orElseThrow().name);
    String renamed = "{'semanticId': {'type': 'ExternalReference', 'keys': ["
        + "{'type': 'GlobalReference', 'value': 'urn:cd:Serial'}]}}";
    assertEquals("serial", ctx.attribute(m, json(renamed), "SerialNo").orElseThrow().name);
    assertTrue(notes().isEmpty(), notes()::toString);
    assertEquals(Optional.empty(), ctx.attribute(m, json("{}"), "Voltage"));
    assertEquals(List.of("machine.voltage: class Machine has no such attribute; value omitted"),
        notes());
  }

  /** Compositions by role name, else by the semanticId of the child's class. */
  @DisplayName("Komposition über Rolle oder semanticId")
  @Test
  void compositionMatching() {
    OdObject m = ctx.object("Machine", machine);
    assertEquals("spindle", ctx.composition(m, json("{}"), "Spindle").orElseThrow().rightRole);
    String axisElement = "{'semanticId': {'type': 'ExternalReference', 'keys': ["
        + "{'type': 'GlobalReference', 'value': 'urn:cd:Axis'}]}}";
    assertEquals("axes", ctx.composition(m, json(axisElement), "XAxis").orElseThrow()
        .rightRole);
    assertEquals(Optional.empty(), ctx.composition(m, json("{}"), "Tool"));
    assertEquals(List.of("machine.tool: class Machine has no such composition; object omitted"),
        notes());
  }

  /** The first value of an attribute is kept; a second one is dropped with a note. */
  @DisplayName("Ein Wert je Attribut")
  @Test
  void setOnce() {
    OdObject m = ctx.object("Machine", machine);
    Attribute name = machine.attributes.get("name");
    ctx.set(m, name, new Literal("\"A\""));
    ctx.set(m, name, new Literal("\"B\""));
    assertEquals(List.of(new OdAttribute("name", new Literal("\"A\""))), m.attributes);
    assertEquals(List.of("machine.name: more than one value; only the first is kept"), notes());
  }

  /** Multi-language values fit only MultiLanguageText attributes, plain values all others. */
  @DisplayName("Mehrsprachige Werte")
  @Test
  void fits() {
    OdObject m = ctx.object("Machine", machine);
    Attribute state = machine.attributes.get("state");
    Attribute name = machine.attributes.get("name");
    assertTrue(ctx.fits(m, state, true));
    assertTrue(ctx.fits(m, name, false));
    assertFalse(ctx.fits(m, name, true));
    assertFalse(ctx.fits(m, state, false));
    assertEquals(List.of(
        "machine.name: a multi-language value does not fit type String; value omitted",
        "machine.state: a plain value does not fit type MultiLanguageText; value omitted"),
        notes());
  }

  /** Values in the notation of the type; a value that does not fit is kept as string. */
  @DisplayName("Werte und Hinweise")
  @Test
  void literal() {
    OdObject m = ctx.object("Machine", machine);
    Attribute speed = machine.attributes.get("speed");
    assertEquals(new Literal("1200"), ctx.literal(m, speed, "1.2e3"));
    assertTrue(notes().isEmpty());
    assertEquals(new Literal("\"fast\""), ctx.literal(m, speed, "fast"));
    assertEquals(List.of("machine.speed: value \"fast\" does not fit type double; "
        + "kept as string"), notes());
  }

  /** Lang strings become an anonymous MultiLanguageText object with a map of the texts. */
  @DisplayName("MultiLanguageText-Objekt")
  @Test
  void multiLanguageText() {
    Value value = ctx.multiLanguageText(json(
        "[{'language': 'en', 'text': 'running'}, {'language': 'de', 'text': 'l\\u00e4uft'}]"));
    OdObject texts = ((ObjectValue) value).object();
    assertEquals("", texts.name);
    assertEquals("MultiLanguageText", texts.type.name);
    assertEquals(List.of(new OdAttribute("texts",
        new Literal("[\"en\" -> \"running\", \"de\" -> \"läuft\"]"))), texts.attributes);
    assertFalse(ctx.od().objects.contains(texts));
  }

  /** {@code object.member} locates a note. */
  @DisplayName("Ort eines Hinweises")
  @Test
  void where() {
    assertEquals("machine.speed", OdContext.where(new OdObject("machine", machine), "speed"));
  }
}
