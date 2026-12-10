package de.wortmann.aas2cd;

import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.OdModel;
import de.wortmann.aas2cd.model.OdModel.OdAttribute;
import de.wortmann.aas2cd.model.OdModel.OdLink;
import de.wortmann.aas2cd.model.OdModel.OdObject;

import java.util.List;

/**
 * Checks an object diagram against the classes its objects are typed by, beyond what the
 * MontiCore CoCos of OD4Development check (types and object references):
 *
 * <ul>
 *   <li>every attribute of an object exists in its class,</li>
 *   <li>mandatory attributes (multiplicity {@code 1}) have a value,</li>
 *   <li>every link instantiates an association of the source's class to the target's class,</li>
 *   <li>the number of links per role respects the multiplicity of the association.</li>
 * </ul>
 *
 * <p>Value types are checked when the values are created ({@link ObjectDiagramBuilder}).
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
    for (OdObject o : od.objects) {
      checkAttributes(o);
      checkLinkCounts(o);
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
      if (!o.type.attributes.containsKey(value.name())) {
        od.warn(o.name + ": class " + o.type.name + " has no attribute " + value.name());
      }
    }
    for (Attribute a : o.type.attributes.values()) {
      boolean present = o.attributes.stream().anyMatch(v -> v.name().equals(a.name));
      if (a.card == Card.ONE && !present) {
        od.warn(o.name + ": mandatory attribute " + a.name + " has no value");
      }
    }
  }

  /** Links per role within the multiplicity of the association. */
  private void checkLinkCounts(OdObject o) {
    for (Association a : associations(o)) {
      long count = od.links.stream()
          .filter(l -> l.source().equals(o) && l.role().equals(a.rightRole)).count();
      if (count == 0 && !a.rightCard.allowsZero()) {
        od.warn(o.name + ": link " + a.rightRole + " is missing (cardinality " + a.rightCard.text
            + ")");
      } else if (count > 1 && !a.rightCard.allowsMany()) {
        od.warn(o.name + ": " + count + " links " + a.rightRole + " (cardinality "
            + a.rightCard.text + ")");
      }
    }
  }

  /** Associations and compositions starting at the object's class. */
  private List<Association> associations(OdObject o) {
    return cd.associations().stream().filter(a -> a.left.equals(o.type)).toList();
  }
}
