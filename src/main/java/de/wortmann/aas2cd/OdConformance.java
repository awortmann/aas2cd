package de.wortmann.aas2cd;

import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.OdModel;
import de.wortmann.aas2cd.model.OdModel.Absent;
import de.wortmann.aas2cd.model.OdModel.ListValue;
import de.wortmann.aas2cd.model.OdModel.ObjectValue;
import de.wortmann.aas2cd.model.OdModel.OdAttribute;
import de.wortmann.aas2cd.model.OdModel.OdLink;
import de.wortmann.aas2cd.model.OdModel.OdObject;
import de.wortmann.aas2cd.model.OdModel.Value;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Checks an object diagram against the classes its objects are typed by, beyond what the
 * MontiCore CoCos of OD4Development check (types and object references):
 *
 * <ul>
 *   <li>every attribute of an object exists in its class,</li>
 *   <li>mandatory attributes (multiplicity {@code 1}) have a value,</li>
 *   <li>list values are nested as deep as the attribute's type, and objects in them have the
 *       innermost type of the attribute,</li>
 *   <li>every link instantiates an association of the source's class to the target's class,</li>
 *   <li>the number of links per role respects the multiplicity of the association.</li>
 * </ul>
 *
 * <p>Objects inside attribute values (items of nested lists) are checked like the other
 * objects. Literal types are checked when the values are created ({@link ObjectDiagramBuilder}).
 * Violations are reported as notes of the object diagram.
 */
final class OdConformance {

  private final OdModel od;
  private final CdModel cd;

  /**
   * Creates a check for an object diagram.
   *
   * @param od the object diagram, whose notes receive the violations
   * @param cd the class diagram that types its objects
   */
  OdConformance(OdModel od, CdModel cd) {
    this.od = od;
    this.cd = cd;
  }

  /** Checks all objects and links. */
  void check() {
    Deque<OdObject> pending = new ArrayDeque<>(od.objects);
    while (!pending.isEmpty()) {
      OdObject o = pending.poll();
      checkAttributes(o);
      checkLinkCounts(o);
      for (OdAttribute value : o.attributes) {
        Attribute a = o.type.attributes().get(value.name());
        if (a != null) {
          checkValue(o, a, value.value(), listDepth(a.type()), pending);
        }
      }
    }
    for (OdLink link : od.links) {
      boolean typed = associations(link.source()).stream().anyMatch(a ->
          a.rightRole.equals(link.role()) && a.right.equals(link.target().type));
      if (!typed) {
        od.warn(link.source().name + ": no association " + link.role() + " from "
            + link.source().type.name + " to " + link.target().type.name);
      }
    }
  }

  /** Attributes exist in the class; mandatory ones have a value. */
  private void checkAttributes(OdObject o) {
    for (OdAttribute value : o.attributes) {
      if (!o.type.attributes().containsKey(value.name())) {
        od.warn(o.name + ": class " + o.type.name + " has no attribute " + value.name());
      }
    }
    for (Attribute a : o.type.attributes().values()) {
      boolean present = o.attributes.stream().anyMatch(v -> v.name().equals(a.name));
      if (a.card() == Card.ONE && !present) {
        od.warn(o.name + ": mandatory attribute " + a.name + " has no value");
      }
    }
  }

  /**
   * A value against the attribute's type: lists as deep as {@code depth}, objects at the
   * innermost level of the innermost type. Objects found are added to {@code pending}, to be
   * checked in turn.
   */
  private void checkValue(OdObject o, Attribute a, Value value, int depth,
      Deque<OdObject> pending) {
    String where = o.name + "." + a.name;
    if (value instanceof ListValue list) {
      if (depth == 0) {
        od.warn(where + ": list value for type " + a.type());
        return;
      }
      list.items().forEach(item -> checkValue(o, a, item, depth - 1, pending));
    } else if (depth > 0 && !(value instanceof Absent)) {
      od.warn(where + ": single value for type " + a.type());
    } else if (value instanceof ObjectValue object) {
      String innermost = innermostType(a.type());
      if (!object.object().type.name.equals(innermost)) {
        od.warn(where + ": object of class " + object.object().type.name + " for type "
            + a.type());
      }
      pending.add(object.object());
    }
  }

  /** Number of {@code List<...>} around the innermost type. */
  private static int listDepth(String type) {
    int depth = 0;
    for (String t = type; t.startsWith("List<"); t = t.substring("List<".length())) {
      depth++;
    }
    return depth;
  }

  /** The type inside all {@code List<...>} and {@code Optional<...>}. */
  private static String innermostType(String type) {
    String t = type;
    while (t.startsWith("List<") || t.startsWith("Optional<")) {
      t = t.substring(t.indexOf('<') + 1, t.length() - 1);
    }
    return t;
  }

  /** Links per role within the multiplicity of the association. */
  private void checkLinkCounts(OdObject o) {
    for (Association a : associations(o)) {
      long count = od.links.stream()
          .filter(l -> l.source().equals(o) && l.role().equals(a.rightRole)).count();
      if (count == 0 && !a.rightCard().allowsZero()) {
        od.warn(o.name + ": link " + a.rightRole + " is missing (cardinality " + a.rightCard().text
            + ")");
      } else if (count > 1 && !a.rightCard().allowsMany()) {
        od.warn(o.name + ": " + count + " links " + a.rightRole + " (cardinality "
            + a.rightCard().text + ")");
      }
    }
  }

  /** Associations and compositions starting at the object's class. */
  private List<Association> associations(OdObject o) {
    return cd.associations().stream().filter(a -> a.left.equals(o.type)).toList();
  }
}
