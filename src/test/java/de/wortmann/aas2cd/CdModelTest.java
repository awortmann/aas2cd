package de.wortmann.aas2cd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.CdModel.CdEnum;
import de.wortmann.aas2cd.model.CdModel.Method;
import de.wortmann.aas2cd.model.OdModel;
import de.wortmann.aas2cd.model.TypeKey;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * U9: unit tests of the encapsulation of the class diagram model ({@link CdModel}): the
 * invariants its setters guarantee, the read-only views of its collections, and a structural
 * test that keeps the model package free of public mutable fields.
 */
@DisplayName("U9: Zwischenmodell (Kapselung)")
class CdModelTest {

  // ---------------------------------------------------------------------------------------------
  // Multiplicities
  // ---------------------------------------------------------------------------------------------

  /**
   * {@link Card#widen} for all 16 pairs: the result allows everything both allow, nothing
   * more; it is commutative and idempotent.
   */
  @DisplayName("Card.widen: alle Paare")
  @ParameterizedTest(name = "{0}")
  @EnumSource(Card.class)
  void widen(Card a) {
    for (Card b : Card.values()) {
      Card w = a.widen(b);
      assertEquals(a.allowsZero() || b.allowsZero(), w.allowsZero(), a + " widen " + b);
      assertEquals(a.allowsMany() || b.allowsMany(), w.allowsMany(), a + " widen " + b);
      assertEquals(w, b.widen(a), "commutative");
      assertEquals(w, w.widen(a), "idempotent");
      assertEquals(w, w.widen(b), "idempotent");
    }
  }

  /** The multiplicity of an attribute only widens; widening with a narrower one keeps it. */
  @DisplayName("Attribut: Multiplizität wird nie enger")
  @Test
  void attributeCardNeverNarrows() {
    Attribute a = new Attribute("depth", "double", Card.ONE);
    a.widenCard(Card.OPTIONAL);
    assertEquals(Card.OPTIONAL, a.card());
    a.widenCard(Card.ONE);
    assertEquals(Card.OPTIONAL, a.card());
    a.widenCard(Card.SOME);
    assertEquals(Card.MANY, a.card());
    assertEquals("List<Double>", a.type());
  }

  /** Equal types are kept; a conflict turns the attribute into String, for good. */
  @DisplayName("Attribut: Typkonflikt ergibt String")
  @Test
  void attributeTypeConflict() {
    Attribute a = new Attribute("value", "double", Card.ONE);
    assertFalse(a.mergeType("double"));
    assertEquals("double", a.baseType());
    assertTrue(a.mergeType("int"));
    assertEquals("String", a.baseType());
    assertFalse(a.mergeType("String"));
    assertTrue(a.mergeType("double"));
    assertEquals("String", a.baseType());
  }

  /** Attributes need name, type and multiplicity. */
  @DisplayName("Attribut: Pflichtangaben")
  @Test
  void attributeRequiresValues() {
    assertThrows(NullPointerException.class, () -> new Attribute(null, "int", Card.ONE));
    assertThrows(NullPointerException.class, () -> new Attribute("a", null, Card.ONE));
    assertThrows(NullPointerException.class, () -> new Attribute("a", "int", null));
    Attribute a = new Attribute("a", "int", Card.ONE);
    assertThrows(NullPointerException.class, () -> a.widenCard(null));
  }

  // ---------------------------------------------------------------------------------------------
  // Classes
  // ---------------------------------------------------------------------------------------------

  private static CdClass newClass(CdModel cd, String name) {
    return cd.createClass(TypeKey.builtin(name), name);
  }

  /** The occurrence counter only counts up; members are seen at most once per occurrence. */
  @DisplayName("Klasse: Vorkommen")
  @Test
  void occurrences() {
    CdClass c = newClass(new CdModel("M"), "Machine");
    assertEquals(0, c.occurrences());
    Attribute a = c.addAttribute("name", "String", Card.ONE);
    a.seenIn(c.nextOccurrence());
    a.seenIn(1);
    c.nextOccurrence();
    assertEquals(2, c.occurrences());
    assertEquals(1, a.seen());
    assertTrue(a.seen() <= c.occurrences());
  }

  /** Attributes and methods are only changed through the class; the maps are read-only views. */
  @DisplayName("Klasse: nur lesbare Sichten")
  @Test
  void readOnlyViews() {
    CdModel cd = new CdModel("M");
    CdClass c = newClass(cd, "Machine");
    Attribute name = c.addAttribute("name", "String", Card.ONE);
    Method start = new Method("start", null, Card.ONE, List.of());
    assertEquals(Optional.empty(), c.addMethod(start));
    assertEquals(Map.of("name", name), c.attributes());
    assertEquals(Map.of("start", start), c.methods());
    Attribute other = new Attribute("x", "int", Card.ONE);
    assertThrows(UnsupportedOperationException.class, () -> c.attributes().put("x", other));
    assertThrows(UnsupportedOperationException.class, () -> c.attributes().remove("name"));
    assertThrows(UnsupportedOperationException.class, () -> c.methods().clear());
    CdEnum e = cd.createEnum(TypeKey.builtin("Mode"), "Mode");
    e.addConstant("ON", "on");
    assertThrows(UnsupportedOperationException.class, () -> e.constants().put("OFF", "off"));
    assertEquals(Map.of("ON", "on"), e.constants());
  }

  /**
   * An attribute needs a name reserved for an attribute, so that it cannot take the name of a
   * role; a second attribute of the same name is refused.
   */
  @DisplayName("Klasse: Attributnamen")
  @Test
  void attributeNames() {
    CdClass c = newClass(new CdModel("M"), "Machine");
    String role = c.reserveMember("axis", "comp:Axis");
    assertEquals("axis", role);
    IllegalArgumentException taken = assertThrows(IllegalArgumentException.class,
        () -> c.addAttribute("axis", "String", Card.ONE));
    assertEquals("name axis of Machine is taken by comp:Axis", taken.getMessage());
    assertThrows(IllegalArgumentException.class,
        () -> c.addAttribute(new Attribute("axis", "String", Card.ONE)));
    assertThrows(IllegalArgumentException.class,
        () -> c.addAttribute(new Attribute("unreserved", "String", Card.ONE)));
    // the translator reserves first; a clash yields a numbered name
    String name = c.reserveMember("axis", CdClass.ATTRIBUTE_IDENTITY + "Axis");
    assertEquals("axis2", name);
    c.addAttribute(new Attribute(name, "String", Card.ONE));
    assertThrows(IllegalArgumentException.class,
        () -> c.addAttribute(new Attribute(name, "int", Card.ONE)));
    assertEquals(List.of("axis2"), List.copyOf(c.attributes().keySet()));
  }

  /** The first method of a name is kept; the caller gets the existing one to report a clash. */
  @DisplayName("Klasse: Methoden")
  @Test
  void methods() {
    CdClass c = newClass(new CdModel("M"), "Machine");
    Method first = new Method("start", null, Card.ONE, List.of());
    Method second = new Method("start", "boolean", Card.ONE, List.of());
    c.addMethod(first);
    assertSame(first, c.addMethod(second).orElseThrow());
    assertSame(first, c.methods().get("start"));
  }

  /** Constants must be identifiers and unique. */
  @DisplayName("Enum: Konstanten")
  @Test
  void constants() {
    CdEnum e = new CdModel("M").createEnum(TypeKey.builtin("Mode"), "Mode");
    e.addConstant("VERY_HIGH", "Very high");
    assertThrows(IllegalArgumentException.class, () -> e.addConstant("VERY_HIGH", "x"));
    assertThrows(IllegalArgumentException.class, () -> e.addConstant("Very high", "x"));
    assertThrows(IllegalArgumentException.class, () -> e.addConstant("5", "5"));
    assertThrows(NullPointerException.class, () -> e.addConstant("LOW", null));
    assertEquals(Map.of("VERY_HIGH", "Very high"), e.constants());
  }

  // ---------------------------------------------------------------------------------------------
  // Associations and diagram
  // ---------------------------------------------------------------------------------------------

  /**
   * Merging equal associations widens both ends, never narrows; other roles stay separate; a
   * role cannot be a composition and an association at once.
   */
  @DisplayName("Assoziation: Zusammenführen erweitert")
  @Test
  void associationMerge() {
    CdModel cd = new CdModel("M");
    CdClass machine = newClass(cd, "Machine");
    CdClass axis = newClass(cd, "Axis");
    Association a = cd.addAssociation(Association.composition(machine, axis, "axes", Card.ONE));
    assertSame(a, cd.addAssociation(Association.composition(machine, axis, "axes",
        Card.OPTIONAL)));
    assertEquals(Card.OPTIONAL, a.rightCard());
    cd.addAssociation(Association.composition(machine, axis, "axes", Card.ONE));
    assertEquals(Card.OPTIONAL, a.rightCard());
    assertEquals(Card.ONE, a.leftCard());
    a.widenRightCard(Card.SOME);
    assertEquals(Card.MANY, a.rightCard());
    cd.addAssociation(Association.composition(machine, axis, "spare", Card.ONE));
    assertEquals(2, cd.associations().size());
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
        () -> cd.addAssociation(Association.directed(machine, axis, "axes", Card.ONE)));
    assertEquals("role axes of Machine is a composition already", e.getMessage());
    assertEquals(2, cd.associations().size());
  }

  /**
   * Names of named associations are unique in the diagram, as CD4Code requires: the association
   * a new one merges with keeps its name, a name taken by another one is qualified with the
   * source class and then numbered.
   */
  @DisplayName("Assoziation: eindeutige Namen")
  @Test
  void associationNames() {
    CdModel cd = new CdModel("M");
    CdClass node = newClass(cd, "Node");
    CdClass entryNode = newClass(cd, "EntryNode");
    assertEquals("hasPart", cd.associationName("hasPart", node, "hasPart", node));
    cd.addAssociation(Association.named("hasPart", node, node, "hasPart", Card.MANY));
    // same association again: keeps its name
    assertEquals("hasPart", cd.associationName("hasPart", node, "hasPart", node));
    // other association with the same name: qualified with the source class
    String qualified = cd.associationName("hasPart", entryNode, "hasPart", node);
    assertEquals("entryNodeHasPart", qualified);
    cd.addAssociation(Association.named(qualified, entryNode, node, "hasPart", Card.MANY));
    // still taken: numbered
    assertEquals("entryNodeHasPart2", cd.associationName("hasPart", entryNode, "part", node));
    // unnamed associations do not block names
    cd.addAssociation(Association.directed(node, entryNode, "uses", Card.ONE));
    assertEquals("uses", cd.associationName("uses", node, "usedBy", entryNode));
  }

  /** Only roles with several targets can be ordered; unordering is always possible. */
  @DisplayName("Assoziation: geordnet nur bei mehreren Zielen")
  @Test
  void ordered() {
    CdModel cd = new CdModel("M");
    CdClass machine = newClass(cd, "Machine");
    CdClass axis = newClass(cd, "Axis");
    Association single = Association.directed(machine, axis, "main", Card.OPTIONAL);
    IllegalStateException e = assertThrows(IllegalStateException.class,
        () -> single.setOrdered(true));
    assertEquals("role main [0..1] has at most one target and cannot be ordered",
        e.getMessage());
    single.setOrdered(false);
    assertFalse(single.ordered());
    Association many = Association.composition(machine, axis, "axes", Card.SOME);
    many.setOrdered(true);
    assertTrue(many.ordered());
    many.widenRightCard(Card.OPTIONAL);
    assertTrue(many.ordered() && many.rightCard().allowsMany());
  }

  /** A blank package means no package. */
  @DisplayName("Diagramm: Package")
  @Test
  void packageName() {
    CdModel cd = new CdModel("M");
    assertNull(cd.packageName());
    cd.setPackageName("de.example");
    assertEquals("de.example", cd.packageName());
    cd.setPackageName("  ");
    assertNull(cd.packageName());
  }

  // ---------------------------------------------------------------------------------------------
  // Structure
  // ---------------------------------------------------------------------------------------------

  /**
   * Structural test of the model package: every field of the model classes (including nested
   * ones) is private or final, so that state changes only through methods with invariants.
   * Lists that remain public final are documented as such in the TODO.
   */
  @DisplayName("Struktur: keine öffentlich veränderbaren Felder")
  @Test
  void noPublicMutableFields() {
    List<String> violations = new ArrayList<>();
    for (Class<?> c : modelClasses()) {
      for (Field f : c.getDeclaredFields()) {
        int m = f.getModifiers();
        if (!f.isSynthetic() && !Modifier.isPrivate(m) && !Modifier.isFinal(m)) {
          violations.add(c.getSimpleName() + "." + f.getName());
        }
      }
    }
    assertEquals(List.of(), violations);
  }

  /** The model classes: CdModel, OdModel, TypeKey and all their nested classes. */
  private static List<Class<?>> modelClasses() {
    List<Class<?>> result = new ArrayList<>();
    List<Class<?>> pending = new ArrayList<>(List.of(CdModel.class, OdModel.class,
        TypeKey.class));
    while (!pending.isEmpty()) {
      Class<?> c = pending.remove(0);
      result.add(c);
      pending.addAll(List.of(c.getDeclaredClasses()));
    }
    assertTrue(result.size() > 10, result::toString);
    return result;
  }
}
