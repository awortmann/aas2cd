package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.CdModel.Stereotype;
import de.wortmann.aas2cd.model.OdModel;
import de.wortmann.aas2cd.model.OdModel.ListValue;
import de.wortmann.aas2cd.model.OdModel.Literal;
import de.wortmann.aas2cd.model.OdModel.OdAttribute;
import de.wortmann.aas2cd.model.OdModel.OdLink;
import de.wortmann.aas2cd.model.OdModel.OdObject;
import de.wortmann.aas2cd.model.TypeKey;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U12: unit tests of {@link OdLinks}: links from ReferenceElements, relationships and shells,
 * resolved by the element paths of the registered objects.
 */
@DisplayName("U12: OdLinks")
class OdLinksTest {

  private CdClass shellType;
  private OdContext ctx;
  private OdObject machine;
  private OdObject axis;
  private OdObject controller;
  private OdLinks links;

  /**
   * Classes {@code Machine} (attribute {@code manual: String}), {@code Axis},
   * {@code Controller} and the shell class of {@code urn:aas:1}; associations
   * {@code Machine -> (activeAxis) Axis}, {@code controlledBy: Axis -> (controlledBy)
   * Controller} and {@code Shell -> (machine) Machine}. Objects: {@code machine} for submodel
   * {@code urn:sm:1}, {@code axis} and {@code controller} for its collections.
   */
  @BeforeEach
  void setUp() {
    CdModel cd = new CdModel("Machine");
    CdClass machineType = cd.createClass(TypeKey.builtin("Machine"), "Machine");
    CdClass axisType = cd.createClass(TypeKey.builtin("Axis"), "Axis");
    CdClass controllerType = cd.createClass(TypeKey.builtin("Controller"), "Controller");
    shellType = cd.createClass(TypeKey.shell("urn:aas:1"), "MachineAAS");
    machineType.addAttribute("manual", "String", Card.OPTIONAL);
    cd.addAssociation(Association.directed(machineType, axisType, "activeAxis", Card.OPTIONAL));
    cd.addAssociation(Association.named("controlledBy", axisType, controllerType,
        "controlledBy", Card.MANY));
    cd.addAssociation(Association.directed(shellType, machineType, "machine", Card.ONE));
    ctx = new OdContext(cd, new OdModel("MachineInstances", "instances", "Machine"));
    machine = ctx.object("Machine", machineType);
    axis = ctx.object("Axis", axisType);
    controller = ctx.object("Controller", controllerType);
    ctx.register("urn:sm:1", machine);
    ctx.register("urn:sm:1|Axis", axis);
    ctx.register("urn:sm:1|Controller", controller);
    links = new OdLinks(ctx);
  }

  private static String modelRef(String... path) {
    StringBuilder keys = new StringBuilder();
    for (int i = 0; i < path.length; i++) {
      keys.append(i == 0 ? "" : ", ").append("{'type': '")
          .append(i == 0 ? "Submodel" : "SubmodelElementCollection").append("', 'value': '")
          .append(path[i]).append("'}");
    }
    return "{'type': 'ModelReference', 'keys': [" + keys + "]}";
  }

  /** A resolvable reference with an association becomes a link with the association's role. */
  @DisplayName("Referenz wird Link")
  @Test
  void referenceLink() {
    links.reference(machine, json("{'value': " + modelRef("urn:sm:1", "Axis") + "}"),
        "ActiveAxis");
    assertEquals(List.of(new OdLink(false, machine, "activeAxis", axis)), ctx.od().links);
    assertTrue(ctx.od().warnings.isEmpty(), ctx.od().warnings::toString);
  }

  /** A reference to an element that is no object is reported, not linked. */
  @DisplayName("Ziel nicht in den Instanzen")
  @Test
  void referenceUnresolved() {
    links.reference(machine, json("{'value': " + modelRef("urn:sm:1", "Spindle") + "}"),
        "ActiveAxis");
    links.reference(machine, json("{'value': {'type': 'ExternalReference', 'keys': "
        + "[{'type': 'GlobalReference', 'value': 'urn:x'}]}}"), "ActiveAxis");
    assertTrue(ctx.od().links.isEmpty());
    assertEquals(List.of("machine.activeAxis: referenced element is not part of the instances; "
        + "link omitted"), ctx.od().warnings);
  }

  /** Without association the reference is a text value, if the class has such an attribute. */
  @DisplayName("Referenz als Text")
  @Test
  void referenceAsText() {
    links.reference(machine, json("{'value': {'type': 'ExternalReference', 'keys': "
        + "[{'type': 'GlobalReference', 'value': 'https://example.org/manual.pdf'}]}}"),
        "Manual");
    assertEquals(List.of(new OdAttribute("manual",
        new Literal("\"https://example.org/manual.pdf\""))), machine.attributes);
    links.reference(machine, json("{}"), "Manual");
    assertEquals(1, machine.attributes.size());
  }

  /**
   * A list of references: items that resolve to an object become links of the association to
   * its class (here with the numbered role {@code documents2}); the others become the values of
   * the {@code List<String>} attribute; an item without association to its target's class or
   * without value is reported or skipped.
   */
  @DisplayName("Referenzliste")
  @Test
  void referenceList() {
    machine.type.addAttribute("documents", "String", Card.MANY)
        .addStereotype(Stereotype.of("reference"));
    ctx.cd().addAssociation(Association.directed(machine.type, axis.type, "documents2",
        Card.MANY));
    links.referenceList(machine, json("{'value': [{'value': " + modelRef("urn:sm:1", "Axis")
        + "}, {'value': {'type': 'ExternalReference', 'keys': [{'type': 'GlobalReference', "
        + "'value': 'urn:doc:1'}]}}, {'value': " + modelRef("urn:sm:1", "Controller")
        + "}, {}]}"), "Documents");
    assertEquals(List.of(new OdLink(false, machine, "documents2", axis)), ctx.od().links);
    assertEquals(List.of(new OdAttribute("documents",
        new ListValue(List.of(new Literal("\"urn:doc:1\""))))), machine.attributes);
    assertEquals(List.of("machine.documents: no association to Controller; link omitted"),
        ctx.od().warnings);
  }

  /** Without a text attribute an unresolved item is reported, as a single reference is. */
  @DisplayName("Referenzliste ohne Textattribut")
  @Test
  void referenceListWithoutAttribute() {
    links.referenceList(machine, json("{'value': [{'value': " + modelRef("urn:sm:1", "Spindle")
        + "}]}"), "Spares");
    assertTrue(ctx.od().links.isEmpty());
    assertTrue(machine.attributes.isEmpty());
    assertEquals(List.of("machine.spares: referenced element is not part of the instances; "
        + "link omitted"), ctx.od().warnings);
  }

  /** A relationship between two objects becomes a link of the association with its name. */
  @DisplayName("Relation wird Link")
  @Test
  void relationship() {
    links.relationship(json("{'first': " + modelRef("urn:sm:1", "Axis") + ", 'second': "
        + modelRef("urn:sm:1", "Controller") + "}"), "ControlledBy");
    assertEquals(List.of(new OdLink(false, axis, "controlledBy", controller)), ctx.od().links);
  }

  /**
   * Without matching association the relationship is reported; if an end is no object it is
   * left out silently (templates point to placeholders).
   */
  @DisplayName("Relation ohne Assoziation oder Ende")
  @Test
  void relationshipNotLinked() {
    links.relationship(json("{'first': " + modelRef("urn:sm:1", "Axis") + ", 'second': "
        + modelRef("urn:sm:1", "Controller") + "}"), "Drives");
    links.relationship(json("{'first': " + modelRef("urn:sm:1", "Axis") + ", 'second': "
        + modelRef("urn:sm:9", "Empty") + "}"), "ControlledBy");
    assertTrue(ctx.od().links.isEmpty());
    assertEquals(List.of("Drives: no association drives from Axis to Controller; link omitted"),
        ctx.od().warnings);
  }

  /**
   * A shell becomes an object linked to its instance submodels; references to templates and
   * unknown submodels are not linked, a shell without instance submodel gets no object.
   */
  @DisplayName("Shell")
  @Test
  void shell() {
    String environment = """
        {'submodels': [
          {'id': 'urn:sm:1', 'kind': 'Instance',
           'submodelElements': [{'modelType': 'Property', 'value': '1'}]},
          {'id': 'urn:sm:T', 'kind': 'Template',
           'submodelElements': [{'modelType': 'Property', 'value': '1'}]}]}""";
    String aas = "{'id': 'urn:aas:1', 'idShort': 'MachineAAS', 'submodels': ["
        + modelRef("urn:sm:1") + ", " + modelRef("urn:sm:T") + ", " + modelRef("urn:sm:x")
        + "]}";
    links.shell(json(aas), json(environment));
    OdObject shell = ctx.od().objects.get(ctx.od().objects.size() - 1);
    assertEquals("machineAAS", shell.name);
    assertEquals(shellType, shell.type);
    assertEquals(List.of(new OdLink(false, shell, "machine", machine)), ctx.od().links);

    int objects = ctx.od().objects.size();
    links.shell(json("{'id': 'urn:aas:1', 'idShort': 'Empty', 'submodels': ["
        + modelRef("urn:sm:T") + "]}"), json(environment));
    links.shell(json("{'id': 'urn:aas:unknown', 'submodels': [" + modelRef("urn:sm:1") + "]}"),
        json(environment));
    assertEquals(objects, ctx.od().objects.size());
  }
}
