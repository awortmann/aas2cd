package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.semanticId;
import static de.wortmann.aas2cd.Naming.memberName;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.CdModel.Stereotype;
import de.wortmann.aas2cd.model.OdModel;
import de.wortmann.aas2cd.model.OdModel.Literal;
import de.wortmann.aas2cd.model.OdModel.ObjectValue;
import de.wortmann.aas2cd.model.OdModel.OdAttribute;
import de.wortmann.aas2cd.model.OdModel.OdObject;
import de.wortmann.aas2cd.model.OdModel.Value;
import de.wortmann.aas2cd.model.TypeKey;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * State of building one object diagram, shared by {@link ObjectDiagramBuilder},
 * {@link OdListValues} and {@link OdLinks}: the diagram, the object names in use, the objects
 * by element path, and the matching of AAS elements to the members of the class diagram.
 *
 * <p>Elements are matched to attributes and roles by name, else by semanticId, so that elements
 * renamed in an instance ({@code EditIdShort}) are found. Values that have no place in the class
 * are omitted and reported as notes of the diagram.
 */
final class OdContext {

  private final CdModel cd;
  private final OdModel od;
  private final Set<String> usedNames = new HashSet<>();
  /** Element path (submodelId|idShort|...) to the object representing that element. */
  private final Map<String, OdObject> objectAt = new HashMap<>();

  /**
   * Creates the state for one object diagram.
   *
   * @param cd the class diagram that types the objects
   * @param od the object diagram being built
   */
  OdContext(CdModel cd, OdModel od) {
    this.cd = cd;
    this.od = od;
  }

  /**
   * The class diagram.
   *
   * @return the class diagram that types the objects
   */
  CdModel cd() {
    return cd;
  }

  /**
   * The object diagram.
   *
   * @return the object diagram being built
   */
  OdModel od() {
    return od;
  }

  // ---------------------------------------------------------------------------------------------
  // Objects
  // ---------------------------------------------------------------------------------------------

  /**
   * A named object of the diagram with a unique name derived from the hint.
   *
   * @param nameHint idShort or other name hint
   * @param type the class of the object
   * @return the object, added to the diagram
   */
  OdObject object(String nameHint, CdClass type) {
    OdObject o = new OdObject(uniqueName(memberName(nameHint)), type);
    od.objects.add(o);
    return o;
  }

  /**
   * An object name not used yet: {@code base}, else {@code base2}, {@code base3}, ...
   *
   * @param base the preferred name
   * @return the name, now reserved
   */
  String uniqueName(String base) {
    String name = base;
    for (int i = 2; !usedNames.add(name); i++) {
      name = base + i;
    }
    return name;
  }

  /**
   * Registers the object that represents an element, for references and relationships.
   *
   * @param path element path of the element
   * @param o its object
   */
  void register(String path, OdObject o) {
    objectAt.put(path, o);
  }

  /**
   * The object that represents an element.
   *
   * @param path element path of the element
   * @return the object, if the element became one
   */
  Optional<OdObject> objectAt(String path) {
    return Optional.ofNullable(objectAt.get(path));
  }

  // ---------------------------------------------------------------------------------------------
  // Matching
  // ---------------------------------------------------------------------------------------------

  /**
   * The attribute for an element: by name, else by semanticId; reported if missing.
   *
   * @param owner the object that receives the value
   * @param e the element
   * @param idShort its idShort
   * @return the attribute of the owner's class
   */
  Optional<Attribute> attribute(OdObject owner, JsonNode e, String idShort) {
    Attribute byName = owner.type.attributes().get(memberName(idShort));
    if (byName != null) {
      return Optional.of(byName);
    }
    Optional<Stereotype> sem = semanticId(e).map(s -> Stereotype.of("semanticId", s));
    Optional<Attribute> bySemantics = owner.type.attributes().values().stream()
        .filter(a -> sem.isPresent() && a.stereotypes.contains(sem.get())).findFirst();
    if (bySemantics.isEmpty()) {
      od.warn(where(owner, memberName(idShort)) + ": class " + owner.type.name
          + " has no such attribute; value omitted");
    }
    return bySemantics;
  }

  /**
   * The composition for a child element: by role name, else by the child's semanticId;
   * reported if missing.
   *
   * @param owner the object that owns the child
   * @param e the child element
   * @param role the role name the composition is expected to have
   * @return the composition from the owner's class
   */
  Optional<Association> composition(OdObject owner, JsonNode e, String role) {
    List<Association> candidates = cd.associations().stream()
        .filter(a -> a.composition && a.left.equals(owner.type)).toList();
    Optional<Association> byRole = candidates.stream()
        .filter(a -> a.rightRole.equals(memberName(role))).findFirst();
    if (byRole.isPresent()) {
      return byRole;
    }
    Optional<TypeKey> key = semanticId(e).map(TypeKey::semantic);
    Optional<Association> bySemantics = candidates.stream()
        .filter(a -> key.isPresent() && a.right.key.equals(key.get())).findFirst();
    if (bySemantics.isEmpty()) {
      od.warn(where(owner, memberName(role)) + ": class " + owner.type.name
          + " has no such composition; object omitted");
    }
    return bySemantics;
  }

  // ---------------------------------------------------------------------------------------------
  // Values
  // ---------------------------------------------------------------------------------------------

  /**
   * Sets an attribute value; a second value for the same attribute is reported and dropped.
   *
   * @param owner the object
   * @param a the attribute
   * @param value the value
   */
  void set(OdObject owner, Attribute a, Value value) {
    if (owner.attributes.stream().anyMatch(v -> v.name().equals(a.name))) {
      od.warn(where(owner, a.name) + ": more than one value; only the first is kept");
      return;
    }
    owner.attributes.add(new OdAttribute(a.name, value));
  }

  /**
   * Whether a (multi-language) property fits the attribute's type: multi-language texts belong
   * to {@code MultiLanguageText} attributes, plain values to all others; reported if not.
   *
   * @param owner the object
   * @param a the attribute
   * @param multiLanguage whether the value is multi-language text
   * @return true if the value fits
   */
  boolean fits(OdObject owner, Attribute a, boolean multiLanguage) {
    String type = OdLiterals.leafType(a);
    boolean textAttribute = multiLanguageTextClass().map(c -> c.name.equals(type))
        .orElse(false);
    if (multiLanguage != textAttribute) {
      od.warn(where(owner, a.name) + ": a " + (multiLanguage ? "multi-language" : "plain")
          + " value does not fit type " + type + "; value omitted");
      return false;
    }
    return true;
  }

  /**
   * A value in the notation of the attribute's (innermost) type ({@link OdLiterals}); a value
   * that does not fit the type is kept as string and reported.
   *
   * @param owner the object
   * @param a the attribute
   * @param raw the AAS value
   * @return the value
   */
  Value literal(OdObject owner, Attribute a, String raw) {
    String type = OdLiterals.leafType(a);
    return OdLiterals.of(cd, type, raw).orElseGet(() -> {
      od.warn(where(owner, a.name) + ": value \"" + raw + "\" does not fit type " + type
          + "; kept as string");
      return OdLiterals.quoted(raw);
    });
  }

  /**
   * Anonymous {@code MultiLanguageText} object with the texts by language.
   *
   * @param langStrings the AAS lang strings
   * @return the object as value
   */
  Value multiLanguageText(JsonNode langStrings) {
    OdObject texts = new OdObject("", multiLanguageTextClass().orElseThrow());
    String map = AasJson.langStrings(langStrings).entrySet().stream()
        .map(t -> OdLiterals.quotedText(t.getKey()) + " -> "
            + OdLiterals.quotedText(t.getValue()))
        .collect(Collectors.joining(", ", "[", "]"));
    texts.attributes.add(new OdAttribute("texts", new Literal(map)));
    return new ObjectValue(texts);
  }

  /**
   * {@code object.member}, to locate a note.
   *
   * @param owner the object
   * @param member the attribute or role
   * @return the location
   */
  static String where(OdObject owner, String member) {
    return owner.name + "." + member;
  }

  /**
   * The class {@code MultiLanguageText}, if the class diagram has one; never created here, so
   * that building the object diagram does not change the class diagram.
   */
  private Optional<CdClass> multiLanguageTextClass() {
    return cd.classByKey(TypeKey.builtin("MultiLanguageText"));
  }
}
