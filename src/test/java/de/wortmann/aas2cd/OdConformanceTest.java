package de.wortmann.aas2cd;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.OdModel;
import de.wortmann.aas2cd.model.OdModel.ListValue;
import de.wortmann.aas2cd.model.OdModel.Literal;
import de.wortmann.aas2cd.model.OdModel.ObjectValue;
import de.wortmann.aas2cd.model.OdModel.OdAttribute;
import de.wortmann.aas2cd.model.OdModel.OdLink;
import de.wortmann.aas2cd.model.OdModel.OdObject;
import de.wortmann.aas2cd.model.TypeKey;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U13: unit tests of {@link OdConformance}, the check of an object diagram against its class
 * diagram beyond the MontiCore CoCos. Each test builds a small object diagram with one kind of
 * violation; a conforming diagram has no notes. T33 checks the nesting of list values.
 */
@DisplayName("U13: OdConformance")
class OdConformanceTest {

  private CdModel cd;
  private CdClass machineType;
  private CdClass axisType;
  private CdClass spindleType;
  private OdModel od;
  private OdObject machine;
  private OdObject axis;

  /**
   * Classes {@code Machine} ({@code name: String} mandatory, {@code note: String} optional,
   * {@code points: List<Point>}), {@code Axis}, {@code Spindle}, {@code Point}
   * ({@code x: double}); compositions {@code Machine -> (axes) Axis [1..*]} and
   * {@code Machine -> (spindle) Spindle [0..1]}. The diagram starts conforming: a machine with
   * name and one axis.
   */
  @BeforeEach
  void setUp() {
    cd = new CdModel("Machine");
    machineType = cd.createClass(TypeKey.builtin("Machine"), "Machine");
    axisType = cd.createClass(TypeKey.builtin("Axis"), "Axis");
    spindleType = cd.createClass(TypeKey.builtin("Spindle"), "Spindle");
    CdClass point = cd.createClass(TypeKey.builtin("Point"), "Point");
    machineType.attributes.put("name", new Attribute("name", "String", Card.ONE));
    machineType.attributes.put("note", new Attribute("note", "String", Card.OPTIONAL));
    machineType.attributes.put("points", new Attribute("points", "Point", Card.MANY));
    point.attributes.put("x", new Attribute("x", "double", Card.ONE));
    cd.addAssociation(Association.composition(machineType, axisType, "axes", Card.SOME));
    cd.addAssociation(Association.composition(machineType, spindleType, "spindle",
        Card.OPTIONAL));
    od = new OdModel("MachineInstances", "instances", "Machine");
    machine = add(new OdObject("machine", machineType));
    machine.attributes.add(new OdAttribute("name", new Literal("\"M1\"")));
    axis = add(new OdObject("axis", axisType));
    od.links.add(new OdLink(true, machine, "axes", axis));
  }

  private OdObject add(OdObject o) {
    od.objects.add(o);
    return o;
  }

  private List<String> check() {
    new OdConformance(od, cd).check();
    return od.warnings;
  }

  /** The diagram of {@link #setUp} has no notes. */
  @DisplayName("Konformes Diagramm")
  @Test
  void conforming() {
    assertEquals(List.of(), check());
  }

  /** An attribute value for an attribute the class does not have. */
  @DisplayName("Unbekanntes Attribut")
  @Test
  void unknownAttribute() {
    machine.attributes.add(new OdAttribute("voltage", new Literal("230")));
    assertEquals(List.of("machine: class Machine has no attribute voltage"), check());
  }

  /** A mandatory attribute ({@code 1}) without value; optional ones may be missing. */
  @DisplayName("Fehlender Pflichtwert")
  @Test
  void mandatoryAttribute() {
    machine.attributes.clear();
    assertEquals(List.of("machine: mandatory attribute name has no value"), check());
  }

  /** A link whose role or target type has no association. */
  @DisplayName("Link ohne Assoziation")
  @Test
  void linkWithoutAssociation() {
    OdObject spindle = add(new OdObject("spindle", spindleType));
    od.links.add(new OdLink(true, machine, "axes", spindle));
    od.links.add(new OdLink(false, axis, "spindle", spindle));
    assertEquals(List.of("machine: no association axes from Machine to Spindle",
        "axis: no association spindle from Axis to Spindle"), check());
  }

  /** Too few links for a role with lower bound 1, too many for a role with upper bound 1. */
  @DisplayName("Anzahl der Links")
  @Test
  void linkCounts() {
    od.links.clear();
    od.links.add(new OdLink(true, machine, "spindle", add(new OdObject("s1", spindleType))));
    od.links.add(new OdLink(true, machine, "spindle", add(new OdObject("s2", spindleType))));
    assertEquals(List.of("machine: link axes is missing (cardinality 1..*)",
        "machine: 2 links spindle (cardinality 0..1)"), check());
  }

  /** Objects inside values are checked like elements of the diagram; so is the nesting. */
  @DisplayName("Objekte in Werten")
  @Test
  void objectsInValues() {
    OdObject p = new OdObject("points_0", cd.classByName("Point").orElseThrow());
    p.attributes.add(new OdAttribute("y", new Literal("1.0")));
    machine.attributes.add(new OdAttribute("points",
        new ListValue(List.of(new ObjectValue(p)))));
    machine.attributes.add(new OdAttribute("note",
        new ListValue(List.of(new Literal("\"a\"")))));
    assertEquals(List.of("machine.note: list value for type Optional<String>",
        "points_0: class Point has no attribute y",
        "points_0: mandatory attribute x has no value"), check());
  }
}
