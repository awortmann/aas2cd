package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.describe;
import static de.wortmann.aas2cd.AasJson.lastKeyValue;
import static de.wortmann.aas2cd.AasJson.modelType;
import static de.wortmann.aas2cd.AasJson.semanticId;
import static de.wortmann.aas2cd.AasJson.text;
import static de.wortmann.aas2cd.Naming.memberName;
import static de.wortmann.aas2cd.TranslationContext.childPath;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.wortmann.aas2cd.AasToCdTranslator.NamedEnvironment;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.CdModel.CdEnum;
import de.wortmann.aas2cd.model.CdModel.Stereotype;
import de.wortmann.aas2cd.model.OdModel;
import de.wortmann.aas2cd.model.OdModel.Absent;
import de.wortmann.aas2cd.model.OdModel.ListValue;
import de.wortmann.aas2cd.model.OdModel.Literal;
import de.wortmann.aas2cd.model.OdModel.ObjectValue;
import de.wortmann.aas2cd.model.OdModel.OdAttribute;
import de.wortmann.aas2cd.model.OdModel.OdLink;
import de.wortmann.aas2cd.model.OdModel.OdObject;
import de.wortmann.aas2cd.model.OdModel.Value;
import de.wortmann.aas2cd.model.TypeKey;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Builds the object diagram with the values of the AAS instances, typed by the classes of the
 * class diagram translated before.
 *
 * <p>Instance submodels ({@code kind = Instance} or without {@code kind}) become objects; their
 * collections, entities, capabilities and list items become linked objects, data elements
 * attribute values. Shells that reference instance submodels become objects linked to them;
 * resolvable references and relationships become links. Template submodels are ignored, also
 * their example values.
 *
 * <p>Elements are matched to attributes and roles of the class by name, else by semanticId, so
 * that elements renamed in an instance ({@code EditIdShort}) are found. Values that have no
 * place in the class are omitted and reported.
 */
final class ObjectDiagramBuilder {

  private final TranslationContext ctx;
  private final CdModel cd;
  private OdModel od;
  private final Set<String> usedNames = new HashSet<>();
  /** Element path (submodelId|idShort|...) to the object representing that element. */
  private final Map<String, OdObject> objectAt = new HashMap<>();
  /** Links that need all objects (references, relationships). */
  private final List<Runnable> deferred = new ArrayList<>();

  /**
   * Creates a builder for the class diagram of a translation run.
   *
   * @param ctx the context of the translation run, after all phases
   */
  ObjectDiagramBuilder(TranslationContext ctx) {
    this.ctx = ctx;
    this.cd = ctx.cd();
  }

  /**
   * Whether a submodel is an instance with at least one value.
   *
   * @param submodel a submodel
   * @return true if it contributes to the object diagram
   */
  static boolean hasInstanceValues(JsonNode submodel) {
    return !"Template".equals(text(submodel, "kind").orElse("Instance"))
        && hasValues(submodel.path("submodelElements"));
  }

  /** Whether any of the elements (recursively) carries a value. */
  private static boolean hasValues(JsonNode elements) {
    for (JsonNode e : elements) {
      JsonNode value = e.path("value");
      boolean data = switch (modelType(e)) {
        case "Property", "File", "Blob" -> !value.asText("").isEmpty();
        case "MultiLanguageProperty" -> !value.isEmpty();
        case "Range" -> e.hasNonNull("min") || e.hasNonNull("max");
        default -> false;
      };
      if (data || hasValues(value.isArray() ? value : e.path("statements"))) {
        return true;
      }
    }
    return false;
  }

  /**
   * Builds the object diagram, if the environments contain instance values.
   *
   * @param environments the translated environments
   * @return the object diagram, empty without instance values
   */
  Optional<OdModel> build(List<NamedEnvironment> environments) {
    List<JsonNode> instances = new ArrayList<>();
    environments.forEach(env -> env.json().path("submodels").forEach(sm -> {
      if (hasInstanceValues(sm)) {
        instances.add(sm);
      }
    }));
    if (instances.isEmpty()) {
      return Optional.empty();
    }
    String pkg = cd.packageName != null && !cd.packageName.isBlank() ? cd.packageName
        : "instances";
    String qualifiedCd = cd.packageName != null && !cd.packageName.isBlank()
        ? cd.packageName + "." + cd.name : cd.name;
    od = new OdModel(cd.name + "Instances", pkg, qualifiedCd);
    for (JsonNode sm : instances) {
      String id = text(sm, "id").orElse("?");
      ctx.classAt(id).ifPresent(c -> {
        OdObject o = object(text(sm, "idShort").orElse("submodel"), c);
        objectAt.put(id, o);
        fill(o, sm.path("submodelElements"), id);
      });
    }
    if (ctx.options().includeShells()) {
      environments.forEach(env -> env.json().path("assetAdministrationShells")
          .forEach(aas -> shell(aas, env.json())));
    }
    deferred.forEach(Runnable::run);
    new OdConformance(od, cd).check();
    return Optional.of(od);
  }

  /** A named object with a unique name derived from the hint. */
  private OdObject object(String nameHint, CdClass type) {
    String base = memberName(nameHint);
    String name = base;
    for (int i = 2; !usedNames.add(name); i++) {
      name = base + i;
    }
    OdObject o = new OdObject(name, type);
    od.objects.add(o);
    return o;
  }

  /**
   * Shell: object linked to the objects of its instance submodels. The references are resolved
   * within the shell's own environment, because instances may reuse the id of their template
   * (as the IDTA example instances do); a shell of a template gets no object.
   */
  private void shell(JsonNode aas, JsonNode environment) {
    Optional<CdClass> type = cd.classByKey(TypeKey.shell(text(aas, "id").orElse("?")));
    Set<String> instanceIds = new HashSet<>();
    environment.path("submodels").forEach(sm -> {
      if (hasInstanceValues(sm)) {
        text(sm, "id").ifPresent(instanceIds::add);
      }
    });
    List<OdObject> submodels = new ArrayList<>();
    for (JsonNode ref : aas.path("submodels")) {
      lastKeyValue(ref).filter(instanceIds::contains).map(objectAt::get)
          .ifPresent(submodels::add);
    }
    if (type.isEmpty() || submodels.isEmpty()) {
      return;
    }
    OdObject shell = object(text(aas, "idShort").orElse("shell"), type.get());
    for (OdObject sm : submodels) {
      cd.associations().stream()
          .filter(a -> !a.composition && a.left.equals(type.get()) && a.right.equals(sm.type))
          .findFirst()
          .ifPresent(a -> od.links.add(new OdLink(false, shell, a.rightRole, sm)));
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Elements
  // ---------------------------------------------------------------------------------------------

  /** Values and linked objects of the elements of one container. */
  private void fill(OdObject owner, JsonNode elements, String path) {
    int index = 0;
    for (JsonNode e : elements) {
      String idShort = text(e, "idShort").orElse(Integer.toString(index));
      element(owner, e, idShort, childPath(path, idShort));
      index++;
    }
  }

  /** Dispatches one element: data elements, child objects, lists, references, relationships. */
  private void element(OdObject owner, JsonNode e, String idShort, String path) {
    switch (modelType(e)) {
      case "Property", "MultiLanguageProperty", "Range", "File", "Blob" ->
          dataElement(owner, e, idShort);
      case "SubmodelElementCollection", "Entity", "Capability" ->
          child(owner, e, idShort, path, idShort);
      case "SubmodelElementList" -> list(owner, e, idShort, path);
      case "ReferenceElement" -> deferred.add(() -> reference(owner, e, idShort));
      case "RelationshipElement", "AnnotatedRelationshipElement" ->
          deferred.add(() -> relationship(e, idShort));
      default -> {
        // operations and events carry no values
      }
    }
  }

  /** Attribute value of a data element, if it has a value. */
  private void dataElement(OdObject owner, JsonNode e, String idShort) {
    switch (modelType(e)) {
      case "Property" -> text(e, "value").ifPresent(v -> attribute(owner, e, idShort)
          .filter(a -> fits(owner, a, false)).ifPresent(a -> set(owner, a, literal(owner, a, v))));
      case "MultiLanguageProperty" -> {
        if (!e.path("value").isEmpty()) {
          attribute(owner, e, idShort).filter(a -> fits(owner, a, true))
              .ifPresent(a -> set(owner, a, multiLanguageText(e.path("value"))));
        }
      }
      case "Range" -> range(owner, e, idShort);
      case "File" -> text(e, "value").ifPresent(v ->
          attribute(owner, e, idShort).ifPresent(a -> set(owner, a, quoted(v))));
      default -> {
        // Blob: the content is omitted ("...")
        if (!e.path("value").asText("").isEmpty()) {
          attribute(owner, e, idShort).ifPresent(a -> set(owner, a, new Absent()));
        }
      }
    }
  }

  /** Range: values of the attributes {@code <idShort>Min} and {@code <idShort>Max}. */
  private void range(OdObject owner, JsonNode e, String idShort) {
    for (String bound : List.of("min", "max")) {
      String name = idShort + Character.toUpperCase(bound.charAt(0)) + bound.substring(1);
      text(e, bound).ifPresent(v -> attribute(owner, e, name)
          .ifPresent(a -> set(owner, a, literal(owner, a, v))));
    }
  }

  /** Collection, entity or capability: linked child object with its own values. */
  private void child(OdObject owner, JsonNode e, String idShort, String path, String role) {
    Optional<Association> composition = composition(owner, e, role);
    if (composition.isEmpty()) {
      return;
    }
    OdObject child = object(idShort, composition.get().right);
    objectAt.put(path, child);
    od.links.add(new OdLink(true, owner, composition.get().rightRole, child));
    if ("Entity".equals(modelType(e))) {
      text(e, "globalAssetId").ifPresent(v -> attribute(child, e, "globalAssetId")
          .ifPresent(a -> set(child, a, quoted(v))));
      fill(child, e.path("statements"), path);
    } else {
      fill(child, e.path("value"), path);
    }
  }

  /** List: linked item objects, or a list value for data elements. */
  private void list(OdObject owner, JsonNode list, String idShort, String path) {
    JsonNode items = list.path("value");
    String elementType = text(list, "typeValueListElement").orElse("?");
    if ("SubmodelElementCollection".equals(elementType) || "Entity".equals(elementType)) {
      String itemName = Naming.singular(idShort);
      for (int i = 0; i < items.size(); i++) {
        child(owner, withListSemantics(list, items.get(i)), itemName, childPath(path, i), idShort);
      }
    } else if (!items.isEmpty()) {
      attribute(owner, list, idShort).ifPresent(a -> set(owner, a, listValue(owner, a, items)));
    }
  }

  /** An item without semanticId gets the list's semanticIdListElement for matching. */
  private static JsonNode withListSemantics(JsonNode list, JsonNode item) {
    if (item.has("semanticId") || !list.has("semanticIdListElement")) {
      return item;
    }
    ObjectNode copy = item.deepCopy();
    copy.set("semanticId", list.get("semanticIdListElement"));
    return copy;
  }

  /** Values of the items of a list of data elements (or of lists of them). */
  private ListValue listValue(OdObject owner, Attribute a, JsonNode items) {
    List<Value> values = new ArrayList<>();
    for (JsonNode item : items) {
      switch (modelType(item)) {
        case "Property", "File" -> text(item, "value")
            .ifPresent(v -> values.add(literal(owner, a, v)));
        case "MultiLanguageProperty" -> {
          if (fits(owner, a, true)) {
            values.add(multiLanguageText(item.path("value")));
          }
        }
        case "SubmodelElementList" -> values.add(listValue(owner, a, item.path("value")));
        default -> od.warn(where(owner, a.name) + ": list item of type " + modelType(item)
            + " omitted");
      }
    }
    return new ListValue(values);
  }

  // ---------------------------------------------------------------------------------------------
  // References and relationships
  // ---------------------------------------------------------------------------------------------

  /** Link for a resolvable reference, else the reference as text if the class has it so. */
  private void reference(OdObject owner, JsonNode e, String idShort) {
    Optional<Association> association = cd.associations().stream()
        .filter(a -> !a.composition && a.left.equals(owner.type)
            && a.rightRole.equals(memberName(idShort)))
        .findFirst();
    if (association.isPresent()) {
      Optional<OdObject> target = resolve(e.path("value"));
      if (target.isPresent()) {
        od.links.add(new OdLink(false, owner, association.get().rightRole, target.get()));
      } else {
        od.warn(where(owner, memberName(idShort))
            + ": referenced element is not part of the instances; link omitted");
      }
    } else if (!e.path("value").isMissingNode() && !e.path("value").isNull()) {
      attribute(owner, e, idShort)
          .ifPresent(a -> set(owner, a, quoted(describe(e.path("value")))));
    }
  }

  /** Link for a relationship whose ends are both objects of the diagram. */
  private void relationship(JsonNode e, String idShort) {
    Optional<OdObject> first = resolve(e.path("first"));
    Optional<OdObject> second = resolve(e.path("second"));
    if (first.isEmpty() || second.isEmpty()) {
      return;
    }
    cd.associations().stream()
        .filter(a -> !a.composition && a.left.equals(first.get().type)
            && a.right.equals(second.get().type) && a.rightRole.equals(memberName(idShort)))
        .findFirst()
        .ifPresentOrElse(
            a -> od.links.add(new OdLink(false, first.get(), a.rightRole, second.get())),
            () -> od.warn(idShort + ": no association " + memberName(idShort) + " from "
                + first.get().type.name + " to " + second.get().type.name + "; link omitted"));
  }

  /** The object for the element a ModelReference points to. */
  private Optional<OdObject> resolve(JsonNode reference) {
    if (!"ModelReference".equals(text(reference, "type").orElse(""))) {
      return Optional.empty();
    }
    String path = null;
    for (JsonNode key : reference.path("keys")) {
      String value = text(key, "value").orElse("");
      path = path == null ? value : childPath(path, value);
    }
    return Optional.ofNullable(path == null ? null : objectAt.get(path));
  }

  // ---------------------------------------------------------------------------------------------
  // Matching and values
  // ---------------------------------------------------------------------------------------------

  /** The attribute for an element: by name, else by semanticId; reported if missing. */
  private Optional<Attribute> attribute(OdObject owner, JsonNode e, String idShort) {
    Attribute byName = owner.type.attributes.get(memberName(idShort));
    if (byName != null) {
      return Optional.of(byName);
    }
    Optional<Stereotype> sem = semanticId(e).map(s -> Stereotype.of("semanticId", s));
    Optional<Attribute> bySemantics = owner.type.attributes.values().stream()
        .filter(a -> sem.isPresent() && a.stereotypes.contains(sem.get())).findFirst();
    if (bySemantics.isEmpty()) {
      od.warn(where(owner, memberName(idShort)) + ": class " + owner.type.name
          + " has no such attribute; value omitted");
    }
    return bySemantics;
  }

  /** The composition for a child element: by role name, else by the child's semanticId. */
  private Optional<Association> composition(OdObject owner, JsonNode e, String role) {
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

  /** Sets an attribute value; a second value for the same attribute is reported and dropped. */
  private void set(OdObject owner, Attribute a, Value value) {
    if (owner.attributes.stream().anyMatch(v -> v.name().equals(a.name))) {
      od.warn(where(owner, a.name) + ": more than one value; only the first is kept");
      return;
    }
    owner.attributes.add(new OdAttribute(a.name, value));
  }

  /**
   * Whether a (multi-language) property fits the attribute's type: multi-language texts belong
   * to {@code MultiLanguageText} attributes, plain values to all others.
   */
  private boolean fits(OdObject owner, Attribute a, boolean multiLanguage) {
    boolean textAttribute = multiLanguageTextClass().map(c -> c.name.equals(a.baseType))
        .orElse(false);
    if (multiLanguage != textAttribute) {
      od.warn(where(owner, a.name) + ": a " + (multiLanguage ? "multi-language" : "plain")
          + " value does not fit type " + a.baseType + "; value omitted");
      return false;
    }
    return true;
  }

  /**
   * A value in the notation of the attribute's type: numbers and booleans as literals, enum
   * values as {@code Enum.CONSTANT}, everything else as string. Values that do not fit the type
   * are kept as string and reported.
   */
  private Value literal(OdObject owner, Attribute a, String raw) {
    String type = a.baseType;
    switch (type) {
      case "int", "long", "double", "float" -> {
        Optional<String> number = number(raw, "int".equals(type) || "long".equals(type));
        if (number.isPresent()) {
          return new Literal(number.get());
        }
      }
      case "boolean" -> {
        String b = raw.strip().toLowerCase(Locale.ROOT);
        if ("true".equals(b) || "1".equals(b)) {
          return new Literal("true");
        }
        if ("false".equals(b) || "0".equals(b)) {
          return new Literal("false");
        }
      }
      case "String", "Date" -> {
        return quoted(raw);
      }
      default -> {
        Optional<Value> constant = enumConstant(type, raw);
        if (constant.isPresent()) {
          return constant.get();
        }
      }
    }
    od.warn(where(owner, a.name) + ": value \"" + raw + "\" does not fit type " + type
        + "; kept as string");
    return quoted(raw);
  }

  /**
   * A number in the notation of MontiCore literals, which know neither a leading {@code +} nor
   * exponents: {@code 2.5e1} becomes {@code 25}, {@code +3} becomes {@code 3}.
   */
  private static Optional<String> number(String raw, boolean integral) {
    try {
      BigDecimal value = new BigDecimal(raw.strip());
      if (integral) {
        return Optional.of(value.toBigIntegerExact().toString());
      }
      return Optional.of(value.toPlainString());
    } catch (NumberFormatException | ArithmeticException e) {
      return Optional.empty();
    }
  }

  /** {@code object.member}, to locate a note. */
  private static String where(OdObject owner, String member) {
    return owner.name + "." + member;
  }

  /** {@code Enum.CONSTANT} for a value of an enum, if the type is an enum with that value. */
  private Optional<Value> enumConstant(String enumName, String raw) {
    for (CdEnum en : cd.enums()) {
      if (en.name.equals(enumName)) {
        return en.constants.entrySet().stream().filter(c -> c.getValue().equals(raw))
            .findFirst().map(c -> new Literal(en.name + "." + c.getKey()));
      }
    }
    return Optional.empty();
  }

  /**
   * The class {@code MultiLanguageText}, if the class diagram has one; never created here, so
   * that building the object diagram does not change the class diagram.
   */
  private Optional<CdClass> multiLanguageTextClass() {
    return cd.classByKey(TypeKey.builtin("MultiLanguageText"));
  }

  /** Anonymous {@code MultiLanguageText} object with the texts by language. */
  private Value multiLanguageText(JsonNode langStrings) {
    OdObject texts = new OdObject("", multiLanguageTextClass().orElseThrow());
    String map = AasJson.langStrings(langStrings).entrySet().stream()
        .map(t -> quotedText(t.getKey()) + " -> " + quotedText(t.getValue()))
        .collect(Collectors.joining(", ", "[", "]"));
    texts.attributes.add(new OdAttribute("texts", new Literal(map)));
    return new ObjectValue(texts);
  }

  private static Literal quoted(String raw) {
    return new Literal(quotedText(raw));
  }

  private static String quotedText(String raw) {
    return "\"" + raw.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        .replace("\r", "") + "\"";
  }
}
