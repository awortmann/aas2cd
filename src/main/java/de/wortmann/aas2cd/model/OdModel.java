package de.wortmann.aas2cd.model;

import de.wortmann.aas2cd.model.CdModel.CdClass;

import java.util.ArrayList;
import java.util.List;

/**
 * Intermediate representation of a UML/P object diagram (OD4Development) with the values of AAS
 * instances. Its objects are typed by the classes of a {@link CdModel}.
 */
public final class OdModel {

  /** A value of an attribute. */
  public sealed interface Value permits Literal, ObjectValue, ListValue, Absent {}

  /**
   * A value in OD4Development notation, e.g. {@code "DE"}, {@code 42} or {@code Priority.HIGH}.
   *
   * @param text the value as it is printed
   */
  public record Literal(String text) implements Value {}

  /**
   * An anonymous object as value, e.g. a {@code MultiLanguageText}.
   *
   * @param object the object (its name is ignored)
   */
  public record ObjectValue(OdObject object) implements Value {}

  /**
   * A list of values, e.g. the items of a SubmodelElementList of properties.
   *
   * @param items the values in order
   */
  public record ListValue(List<Value> items) implements Value {}

  /** A value that is deliberately omitted ({@code ...}), e.g. the content of a Blob. */
  public record Absent() implements Value {}

  /**
   * An attribute with its value.
   *
   * @param name attribute name, as in the class
   * @param value the value
   */
  public record OdAttribute(String name, Value value) {}

  /**
   * An object: an element of the diagram, or an attribute value (anonymous, or named if links
   * may point to it, as items of nested lists).
   */
  public static final class OdObject {
    /** Object name, unique in the diagram ({@code ""} for anonymous objects). */
    public final String name;
    /** The class of the object. */
    public final CdClass type;
    /** Attributes with values, in order. */
    public final List<OdAttribute> attributes = new ArrayList<>();
    /** Comments printed as first lines of the object body, e.g. operation values. */
    public final List<String> comments = new ArrayList<>();

    /**
     * Creates an object.
     *
     * @param name object name, {@code ""} for an anonymous object
     * @param type its class
     */
    public OdObject(String name, CdClass type) {
      this.name = name;
      this.type = type;
    }
  }

  /**
   * A link between two objects, an instance of an association or composition. The role
   * identifies the association.
   *
   * @param composition whether it instantiates a composition
   * @param source the source object
   * @param role role name of the target
   * @param target the target object
   */
  public record OdLink(boolean composition, OdObject source, String role, OdObject target) {}

  /** Name of the object diagram. */
  public final String name;
  /** Package of the object diagram (OD4Development requires one). */
  public final String packageName;
  /** Qualified name of the class diagram whose types are imported, e.g. {@code Nameplate}. */
  public final String classDiagram;
  /** Named objects in creation order. */
  public final List<OdObject> objects = new ArrayList<>();
  /** Links in creation order. */
  public final List<OdLink> links = new ArrayList<>();
  /** Notes about values that could not be represented or do not conform to the classes. */
  public final List<String> warnings = new ArrayList<>();

  /**
   * Creates an empty object diagram.
   *
   * @param name name of the object diagram
   * @param packageName its package
   * @param classDiagram qualified name of the class diagram
   */
  public OdModel(String name, String packageName, String classDiagram) {
    this.name = name;
    this.packageName = packageName;
    this.classDiagram = classDiagram;
  }

  /**
   * Records a note once.
   *
   * @param message the note
   */
  public void warn(String message) {
    if (!warnings.contains(message)) {
      warnings.add(message);
    }
  }
}
