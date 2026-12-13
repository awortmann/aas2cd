package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.describe;
import static de.wortmann.aas2cd.AasJson.lastKeyValue;
import static de.wortmann.aas2cd.AasJson.modelType;
import static de.wortmann.aas2cd.AasJson.text;
import static de.wortmann.aas2cd.Naming.memberName;
import static de.wortmann.aas2cd.OdContext.where;
import static de.wortmann.aas2cd.TranslationContext.childPath;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.wortmann.aas2cd.AasToCdTranslator.NamedEnvironment;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.OdModel;
import de.wortmann.aas2cd.model.OdModel.Absent;
import de.wortmann.aas2cd.model.OdModel.ListValue;
import de.wortmann.aas2cd.model.OdModel.OdLink;
import de.wortmann.aas2cd.model.OdModel.OdObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Builds the object diagram with the values of the AAS instances, typed by the classes of the
 * class diagram translated before.
 *
 * <p>Instance submodels ({@code kind = Instance} or without {@code kind}) become objects; their
 * collections, entities, capabilities and list items become linked objects, data elements
 * attribute values. Items of lists of lists become values of nested lists; collections there
 * become named objects inside the list value, so that links can point to them. Events become
 * linked objects with their state; the variable values of operations become a comment of the
 * owning object, as objects have no invocations. Shells that reference instance submodels
 * become objects linked to them; resolvable references and relationships become links.
 * Template submodels are ignored, also their example values.
 *
 * <p>The builder walks the elements; the state of the diagram and the matching of elements to
 * members are in {@link OdContext}, list values in {@link OdListValues}, links from references,
 * relationships and shells in {@link OdLinks}, and value notation in {@link OdLiterals}.
 */
final class ObjectDiagramBuilder {

  /** Element types whose value becomes an attribute value. */
  private static final Set<String> DATA_ELEMENTS =
      Set.of("Property", "MultiLanguageProperty", "Range", "File", "Blob");

  /** The bounds of a Range, in the order of its attributes. */
  private static final List<String> RANGE_BOUNDS = List.of("min", "max");

  private final TranslationContext ctx;
  private final CdModel cd;
  /** State of the diagram being built; set by {@link #build}. */
  private OdContext od;
  private OdListValues lists;
  private OdLinks links;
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
   * Builds the object diagram, if the environments contain instance values.
   *
   * @param environments the translated environments
   * @return the object diagram, empty without instance values
   */
  Optional<OdModel> build(List<NamedEnvironment> environments) {
    List<JsonNode> instances = new ArrayList<>();
    environments.forEach(env -> env.json().path("submodels").forEach(sm -> {
      if (InstanceValues.isInstanceWithValues(sm)) {
        instances.add(sm);
      }
    }));
    if (instances.isEmpty()) {
      return Optional.empty();
    }
    String pkg = cd.packageName() != null && !cd.packageName().isBlank() ? cd.packageName()
        : "instances";
    String qualifiedCd = cd.packageName() != null && !cd.packageName().isBlank()
        ? cd.packageName() + "." + cd.name : cd.name;
    od = new OdContext(cd, new OdModel(cd.name + "Instances", pkg, qualifiedCd));
    lists = new OdListValues(od, this::fillStructured);
    links = new OdLinks(od);
    for (JsonNode sm : instances) {
      String id = text(sm, "id").orElse("?");
      ctx.classAt(id).ifPresent(c -> {
        OdObject o = od.object(text(sm, "idShort").orElse("submodel"), c);
        od.register(id, o);
        fill(o, sm.path("submodelElements"), id);
      });
    }
    if (ctx.options().includeShells()) {
      environments.forEach(env -> env.json().path("assetAdministrationShells")
          .forEach(aas -> links.shell(aas, env.json())));
    }
    deferred.forEach(Runnable::run);
    new OdConformance(od.od(), cd).check();
    return Optional.of(od.od());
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
    if (DATA_ELEMENTS.contains(modelType(e))) {
      dataElement(owner, e, idShort);
      return;
    }
    switch (modelType(e)) {
      case "SubmodelElementCollection", "Entity", "Capability" ->
          child(owner, e, idShort, path, idShort);
      case "SubmodelElementList" -> list(owner, e, idShort, path);
      case "ReferenceElement" -> deferred.add(() -> links.reference(owner, e, idShort));
      case "RelationshipElement", "AnnotatedRelationshipElement" ->
          deferred.add(() -> links.relationship(e, idShort));
      case "BasicEventElement" -> event(owner, e, idShort, path);
      case "Operation" -> {
        String call = OperationValues.call(e);
        if (!call.isEmpty()) {
          owner.comments.add(call);
        }
      }
      default -> od.od().warn(where(owner, memberName(idShort)) + ": element of type "
          + modelType(e) + " omitted");
    }
  }

  /**
   * Attribute value of a data element, if it has a value; an empty string counts as no value
   * ({@link InstanceValues#lacksValue}), as in the class diagram.
   */
  private void dataElement(OdObject owner, JsonNode e, String idShort) {
    lastKeyValue(e.path("valueId"))
        .ifPresent(v -> owner.comments.add("valueId of " + memberName(idShort) + ": " + v));
    if (InstanceValues.lacksValue(e)) {
      return;
    }
    switch (modelType(e)) {
      case "Property" -> text(e, "value").ifPresent(v -> od.attribute(owner, e, idShort)
          .filter(a -> od.fits(owner, a, false))
          .ifPresent(a -> od.set(owner, a, od.literal(owner, a, v))));
      case "MultiLanguageProperty" -> {
        if (!e.path("value").isEmpty()) {
          od.attribute(owner, e, idShort).filter(a -> od.fits(owner, a, true))
              .ifPresent(a -> od.set(owner, a, od.multiLanguageText(e.path("value"))));
        }
      }
      case "Range" -> range(owner, e, idShort);
      case "File" -> text(e, "value").ifPresent(v ->
          od.attribute(owner, e, idShort)
              .ifPresent(a -> od.set(owner, a, OdLiterals.quoted(v))));
      default -> {
        // Blob: the content is omitted ("...")
        if (!e.path("value").asText("").isEmpty()) {
          od.attribute(owner, e, idShort).ifPresent(a -> od.set(owner, a, new Absent()));
        }
      }
    }
  }

  /** Range: values of the attributes {@code <idShort>Min} and {@code <idShort>Max}. */
  private void range(OdObject owner, JsonNode e, String idShort) {
    for (String bound : RANGE_BOUNDS) {
      text(e, bound).ifPresent(v -> od.attribute(owner, e, boundName(idShort, bound))
          .ifPresent(a -> od.set(owner, a, od.literal(owner, a, v))));
    }
  }

  /**
   * List of ranges: the bounds of the items become the values of the list attributes
   * {@code <idShort>Min} and {@code <idShort>Max}. An item without a bound is reported, because
   * the positions in both lists then no longer correspond.
   */
  private void rangeList(OdObject owner, JsonNode list, String idShort) {
    JsonNode items = list.path("value");
    for (String bound : RANGE_BOUNDS) {
      String name = boundName(idShort, bound);
      List<String> raw = new ArrayList<>();
      items.forEach(item -> text(item, bound).ifPresent(raw::add));
      if (raw.size() < items.size()) {
        od.od().warn(where(owner, memberName(name)) + ": " + (items.size() - raw.size())
            + " of " + items.size() + " ranges without " + bound
            + "; positions differ from the other bound");
      }
      if (!raw.isEmpty()) {
        od.attribute(owner, list, name).ifPresent(a -> od.set(owner, a,
            new ListValue(raw.stream().map(v -> od.literal(owner, a, v)).toList())));
      }
    }
  }

  /** Name of the attribute for one bound of a range, e.g. {@code TravelMin}. */
  private static String boundName(String idShort, String bound) {
    return idShort + Character.toUpperCase(bound.charAt(0)) + bound.substring(1);
  }

  /** Collection, entity or capability: linked child object with its own values. */
  private void child(OdObject owner, JsonNode e, String idShort, String path, String role) {
    part(owner, e, idShort, path, role).ifPresent(child -> fillStructured(child, e, path));
  }

  /** The values of a collection, entity or capability object. */
  private void fillStructured(OdObject o, JsonNode e, String path) {
    if ("Entity".equals(modelType(e))) {
      text(e, "globalAssetId").ifPresent(v -> od.attribute(o, e, "globalAssetId")
          .ifPresent(a -> od.set(o, a, OdLiterals.quoted(v))));
      if (!e.path("specificAssetIds").isEmpty()) {
        od.attribute(o, e, "specificAssetIds").ifPresent(a -> od.set(o, a,
            OdLiterals.stringMap(AasJson.specificAssetIds(e.path("specificAssetIds")))));
      }
      fill(o, e.path("statements"), path);
    } else {
      fill(o, e.path("value"), path);
    }
  }

  /** An object linked to the owner by the composition for the element, if the class has one. */
  private Optional<OdObject> part(OdObject owner, JsonNode e, String name, String path,
      String role) {
    Optional<Association> composition = od.composition(owner, e, role);
    if (composition.isEmpty()) {
      return Optional.empty();
    }
    OdObject part = od.object(name, composition.get().right);
    od.register(path, part);
    od.od().links.add(new OdLink(true, owner, composition.get().rightRole, part));
    return Optional.of(part);
  }

  /** Event: linked object with the state of the event (the attributes of its event class). */
  private void event(OdObject owner, JsonNode e, String idShort, String path) {
    part(owner, e, idShort, path, idShort).ifPresent(event -> {
      if (!e.path("observed").isMissingNode()) {
        eventValue(event, "observed", describe(e.path("observed")));
      }
      for (String field : List.of("direction", "state", "messageTopic", "lastUpdate",
          "minInterval", "maxInterval")) {
        text(e, field).ifPresent(v -> eventValue(event, field, v));
      }
    });
  }

  private void eventValue(OdObject event, String attribute, String raw) {
    Attribute a = event.type.attributes().get(attribute);
    if (a != null) {
      od.set(event, a, od.literal(event, a, raw));
    }
  }

  /** List: linked item objects, or a list value for data elements. */
  private void list(OdObject owner, JsonNode list, String idShort, String path) {
    JsonNode items = list.path("value");
    String elementType = text(list, "typeValueListElement").orElse("?");
    if ("ReferenceElement".equals(elementType)) {
      deferred.add(() -> links.referenceList(owner, list, idShort));
    } else if ("RelationshipElement".equals(elementType)
        || "AnnotatedRelationshipElement".equals(elementType)) {
      for (JsonNode item : items) {
        deferred.add(() -> links.relationship(item, idShort));
      }
    } else if ("SubmodelElementCollection".equals(elementType) || "Entity".equals(elementType)) {
      // since metamodel V3.1, list items may carry an idShort; it names the object
      String itemName = Naming.singular(idShort);
      for (int i = 0; i < items.size(); i++) {
        JsonNode item = items.get(i);
        child(owner, withListSemantics(list, item), text(item, "idShort").orElse(itemName),
            childPath(path, i), idShort);
      }
    } else if ("Range".equals(elementType)) {
      rangeList(owner, list, idShort);
    } else if (!items.isEmpty()) {
      od.attribute(owner, list, idShort).ifPresent(a ->
          od.set(owner, a, lists.of(owner, a, items, path, a.name)));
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
}
