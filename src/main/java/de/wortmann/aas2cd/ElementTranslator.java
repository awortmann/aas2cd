package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.describe;
import static de.wortmann.aas2cd.AasJson.lastKeyValue;
import static de.wortmann.aas2cd.AasJson.modelType;
import static de.wortmann.aas2cd.AasJson.semanticId;
import static de.wortmann.aas2cd.AasJson.text;
import static de.wortmann.aas2cd.Naming.memberName;
import static de.wortmann.aas2cd.Qualifiers.cardinality;
import static de.wortmann.aas2cd.TranslationContext.childPath;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.TranslationContext.PendingOperation;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.CdModel.CdEnum;
import de.wortmann.aas2cd.model.CdModel.Stereotype;
import de.wortmann.aas2cd.model.TypeKey;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Translates shells, submodels and submodel elements into classes, attributes and
 * associations. Each element type has a handler in a dispatch table ({@link #handlers}).
 * Operations are only collected here and translated later by the {@link OperationTranslator};
 * references and relationships are resolved once all classes exist.
 */
final class ElementTranslator {

  /** Translates one element into members of its owner. */
  @FunctionalInterface
  private interface Handler {
    void translate(CdClass owner, int occ, JsonNode e, String path, Card card);
  }

  private final TranslationContext ctx;
  private final CdModel cd;
  private final EnumBuilder enums;
  /** Handler per {@code modelType}. */
  private final Map<String, Handler> handlers;
  /** Type of specific asset ids: name to value. */
  static final String SPECIFIC_ASSET_IDS = "Map<String, String>";

  /** Ending of the comment, and of the note, that the members of a class are unknown. */
  private static final String MEMBERS_UNKNOWN = "; members unknown";
  /** Whether the submodel being translated is a template; only templates state a valueId. */
  private boolean template;
  /**
   * Whether the submodel being translated is an instance that defines its type itself (no
   * template with its semanticId); then its elements without value and without cardinality
   * qualifier become optional.
   */
  private boolean definesType;

  /**
   * Creates an element translator.
   *
   * @param ctx the translation context
   * @param enums builder for value-list enums
   */
  ElementTranslator(TranslationContext ctx, EnumBuilder enums) {
    this.ctx = ctx;
    this.cd = ctx.cd();
    this.enums = enums;
    this.handlers = Map.ofEntries(
        Map.entry("Property", this::property),
        Map.entry("MultiLanguageProperty", (o, occ, e, p, c) -> valueId(
            ctx.attribute(o, occ, e, idShort(e), ctx.multiLanguageText().name, c), e)),
        Map.entry("Range", (o, occ, e, p, c) -> range(o, occ, e, c)),
        Map.entry("File", (o, occ, e, p, c) -> fileOrBlob(o, occ, e, c)),
        Map.entry("Blob", (o, occ, e, p, c) -> fileOrBlob(o, occ, e, c)),
        Map.entry("SubmodelElementCollection", (o, occ, e, p, c) ->
            ctx.compose(o, occ, structuredClass(e, p, idShort(e), null), idShort(e), c)),
        Map.entry("Entity", (o, occ, e, p, c) ->
            ctx.compose(o, occ, structuredClass(e, p, idShort(e), null), idShort(e), c)),
        Map.entry("Capability", (o, occ, e, p, c) ->
            ctx.compose(o, occ, capabilityClass(e, p), idShort(e), c)),
        Map.entry("BasicEventElement", (o, occ, e, p, c) ->
            ctx.compose(o, occ, eventClass(e, p), idShort(e), c)),
        Map.entry("SubmodelElementList", this::list),
        Map.entry("ReferenceElement", (o, occ, e, p, c) ->
            ctx.deferred().add(() -> reference(o, occ, e, c))),
        Map.entry("RelationshipElement", (o, occ, e, p, c) ->
            ctx.deferred().add(() -> relationship(o, e))),
        Map.entry("AnnotatedRelationshipElement", (o, occ, e, p, c) ->
            ctx.deferred().add(() -> relationship(o, e))),
        Map.entry("Operation", (o, occ, e, p, c) ->
            ctx.pendingOperations().add(new PendingOperation(o, e, p, template))));
  }

  private static String idShort(JsonNode e) {
    return text(e, "idShort").orElse(null);
  }

  // ---------------------------------------------------------------------------------------------
  // Identifiables
  // ---------------------------------------------------------------------------------------------

  /**
   * Ends the translation of submodels: elements translated afterwards (the variables of
   * operations) are no longer treated as instance elements, so those without value stay
   * mandatory.
   */
  void endSubmodels() {
    definesType = false;
  }

  /**
   * Prepares the translation of an operation's variables, which happens after all submodels:
   * they state a valueId only if the operation belongs to a template.
   *
   * @param operation the operation about to be translated
   */
  void enterOperation(PendingOperation operation) {
    template = operation.inTemplate();
  }

  /**
   * Submodel: class whose members are the submodel elements.
   *
   * @param sm the submodel
   * @param definesType true for an instance without template, which defines its type itself:
   *     its elements without value and without cardinality qualifier become optional
   */
  void submodel(JsonNode sm, boolean definesType) {
    String id = text(sm, "id").orElse("?");
    CdClass c = ctx.classFor(ctx.typeKey(sm, TypeKey.submodel(id)),
        text(sm, "idShort").orElse("Submodel"), null);
    c.addStereotype(Stereotype.of("submodel"));
    ctx.annotateType(c, sm);
    ctx.register(id, c);
    template = "Template".equals(text(sm, "kind").orElse(""));
    this.definesType = definesType && !template;
    members(c, c.nextOccurrence(), sm.path("submodelElements"), id);
  }

  /**
   * Attributes of a shell for the asset information it states: {@code globalAssetId},
   * {@code specificAssetIds} (name to value) and {@code defaultThumbnail} ({@code <<file>>},
   * with its content type).
   */
  private void assetAttributes(CdClass shell, JsonNode info) {
    int occ = shell.nextOccurrence();
    if (text(info, "globalAssetId").isPresent()) {
      ctx.attribute(shell, occ, null, "globalAssetId", "String", Card.ONE);
    }
    if (!info.path("specificAssetIds").isEmpty()) {
      ctx.attribute(shell, occ, null, "specificAssetIds", SPECIFIC_ASSET_IDS, Card.ONE);
    }
    JsonNode thumbnail = info.path("defaultThumbnail");
    if (text(thumbnail, "path").isPresent()) {
      Attribute a = ctx.attribute(shell, occ, null, "defaultThumbnail", "String", Card.ONE);
      a.addStereotype(Stereotype.of("file"));
      text(thumbnail, "contentType")
          .ifPresent(t -> a.addStereotype(Stereotype.of("contentType", t)));
    }
  }

  /**
   * Shell: class with associations to its submodels; asset type as stereotype, asset ids and
   * thumbnail as attributes.
   *
   * @param aas the asset administration shell
   */
  void shell(JsonNode aas) {
    String name = text(aas, "idShort").orElse("Shell");
    CdClass shell = ctx.classFor(TypeKey.shell(text(aas, "id").orElse("?")), name, null);
    shell.addStereotype(Stereotype.of("aas"));
    JsonNode info = aas.path("assetInformation");
    text(info, "assetKind").ifPresent(k -> shell.addStereotype(Stereotype.of("assetKind", k)));
    text(info, "assetType").ifPresent(t -> shell.addStereotype(Stereotype.of("assetType", t)));
    assetAttributes(shell, info);
    for (JsonNode ref : aas.path("submodels")) {
      String smId = lastKeyValue(ref).orElse(null);
      JsonNode sm = smId == null ? null : ctx.submodelsById().get(smId);
      Optional<CdClass> target = smId == null ? Optional.empty() : ctx.classAt(smId);
      if (sm == null || target.isEmpty()) {
        cd.warn("Shell " + name + ": referenced submodel " + smId + " is not part of the input");
        shell.addComment("submodel " + smId + " (not part of the input)");
        continue;
      }
      String role = shell.reserveMember(
          memberName(text(sm, "idShort").orElse(target.get().name)), "assoc:" + target.get().key);
      cd.addAssociation(
          Association.directed(shell, target.get(), role, cardinality(sm, Card.ONE)));
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Submodel elements
  // ---------------------------------------------------------------------------------------------

  /**
   * Translates the elements of occurrence {@code occ} of {@code owner} into its members.
   *
   * @param owner the class
   * @param occ the occurrence of the class being translated
   * @param elements array of submodel elements
   * @param path path of the element the class was translated from
   */
  void members(CdClass owner, int occ, JsonNode elements, String path) {
    int index = 0;
    for (JsonNode e : elements) {
      member(owner, occ, e, childPath(path, text(e, "idShort").orElse(Integer.toString(index))),
          Card.ONE);
      index++;
    }
  }

  /**
   * Translates one submodel element into members of {@code owner}. Its multiplicity comes from
   * its cardinality qualifier. Without qualifier it is 1, except for an element without value
   * ({@link InstanceValues#lacksValue}) in an instance that defines its type itself: such an
   * element is 0..1, since the metamodel makes values optional. When occurrences are merged, an
   * element that is empty in one occurrence and filled in another thus becomes 0..1 as well.
   *
   * @param owner the class
   * @param occ the occurrence of the class being translated
   * @param e the submodel element
   * @param path its element path
   * @param outer multiplicity of an enclosing container that does not become a class of its own
   *     (a list), else {@code ONE}
   */
  void member(CdClass owner, int occ, JsonNode e, String path, Card outer) {
    Handler handler = handlers.get(modelType(e));
    if (handler == null) {
      owner.addComment("unsupported " + modelType(e) + " " + idShort(e));
      cd.warn(owner.name + "." + idShort(e) + ": unsupported element type " + modelType(e));
      return;
    }
    Card fallback = definesType && InstanceValues.lacksValue(e) ? Card.OPTIONAL : Card.ONE;
    handler.translate(owner, occ, e, path, cardinality(e, fallback).widen(outer));
  }

  /** Property: attribute typed by its value type, or by an enum of its allowed values. */
  private void property(CdClass owner, int occ, JsonNode e, String path, Card card) {
    String vt = text(e, "valueType").orElse("xs:string");
    Optional<CdEnum> valueEnum = enums.enumFor(e, idShort(e), vt, path, owner.name);
    Attribute a = ctx.attribute(owner, occ, e, idShort(e),
        valueEnum.map(en -> en.name).orElse(ValueTypes.cdType(vt)), card);
    if (valueEnum.isEmpty() && ValueTypes.isLossy(vt)) {
      a.addStereotype(Stereotype.of("valueType", vt));
    }
    valueId(a, e);
  }

  /**
   * The {@code valueId} of a property in a template as stereotype (the first one wins when
   * elements are merged); instance values carry theirs into the object diagram instead.
   */
  private void valueId(Attribute a, JsonNode e) {
    if (template && !a.hasStereotypeKey("valueId")) {
      lastKeyValue(e.path("valueId")).ifPresent(v -> a.addStereotype(Stereotype.of("valueId", v)));
    }
  }

  /** Range: two optional attributes {@code <idShort>Min} and {@code <idShort>Max}. */
  private void range(CdClass owner, int occ, JsonNode e, Card card) {
    String vt = text(e, "valueType").orElse("xs:string");
    for (String bound : List.of("Min", "Max")) {
      Attribute a = ctx.attribute(owner, occ, e, idShort(e) + bound, ValueTypes.cdType(vt),
          card.widen(Card.OPTIONAL));
      if (ValueTypes.isLossy(vt)) {
        a.addStereotype(Stereotype.of("valueType", vt));
      }
    }
  }

  /** File or Blob: {@code <<file>>}/{@code <<blob>> String}. */
  private void fileOrBlob(CdClass owner, int occ, JsonNode e, Card card) {
    Attribute a = ctx.attribute(owner, occ, e, idShort(e), "String", card);
    a.addStereotype(Stereotype.of(modelType(e).toLowerCase(Locale.ROOT)));
    if (!a.hasStereotypeKey("contentType")) {
      text(e, "contentType").ifPresent(t -> a.addStereotype(Stereotype.of("contentType", t)));
    }
  }

  /**
   * BasicEventElement: class {@code <<event>>} composed into the owner. The stereotypes carry
   * what the element states (direction, state, observed element, message topic); the
   * attributes hold the state of an event at run time, which object diagrams fill in:
   * {@code observed}, {@code direction} and {@code state} (mandatory), {@code messageTopic},
   * {@code lastUpdate}, {@code minInterval} and {@code maxInterval}. Intervals are
   * {@code xs:duration} values and stay strings.
   */
  private CdClass eventClass(JsonNode e, String path) {
    CdClass c = ctx.classFor(ctx.typeKey(e, TypeKey.path(path)), idShort(e),
        ctx.parentNameOf(path));
    c.addStereotype(Stereotype.of("event"));
    text(e, "direction").ifPresent(d -> c.addStereotype(Stereotype.of("direction", d)));
    text(e, "state").ifPresent(s -> c.addStereotype(Stereotype.of("state", s)));
    if (!e.path("observed").isMissingNode()) {
      c.addStereotype(Stereotype.of("observed", describe(e.path("observed"))));
    }
    text(e, "messageTopic").ifPresent(t -> c.addStereotype(Stereotype.of("messageTopic", t)));
    ctx.annotateType(c, e);
    ctx.register(path, c);
    int occ = c.nextOccurrence();
    ctx.attribute(c, occ, null, "observed", "String", Card.ONE);
    ctx.attribute(c, occ, null, "direction",
        ctx.sharedEnum("EventDirection", "input", "output").name, Card.ONE);
    ctx.attribute(c, occ, null, "state", ctx.sharedEnum("EventState", "on", "off").name,
        Card.ONE);
    ctx.attribute(c, occ, null, "messageTopic", "String", Card.OPTIONAL);
    ctx.attribute(c, occ, null, "lastUpdate", "Date", Card.OPTIONAL);
    ctx.attribute(c, occ, null, "minInterval", "String", Card.OPTIONAL);
    ctx.attribute(c, occ, null, "maxInterval", "String", Card.OPTIONAL);
    return c;
  }

  /**
   * Class for a collection, entity, or element of a list; members are merged into it.
   *
   * @param e the collection or entity
   * @param path its element path
   * @param nameHint preferred class name; null to use the concept description's idShort
   * @param forcedKey identity shared by all items of a list; null to derive it from {@code e}
   * @return the class
   */
  CdClass structuredClass(JsonNode e, String path, String nameHint, TypeKey forcedKey) {
    boolean entity = "Entity".equals(modelType(e));
    String name = nameHint != null ? nameHint
        : semanticId(e).flatMap(ctx.concepts()::idShort).orElse("Element");
    TypeKey key = forcedKey != null ? forcedKey : ctx.typeKey(e, TypeKey.path(path));
    CdClass c = ctx.classFor(key, name, ctx.parentNameOf(path));
    c.addStereotype(Stereotype.of(entity ? "entity" : "collection"));
    ctx.annotateType(c, e);
    ctx.register(path, c);
    int occ = c.nextOccurrence();
    if (entity) {
      if (!e.path("statements").isEmpty()) {
        membersKnown(c);
      }
      entityMembers(c, occ, e, path);
    } else if (e.path("value").isEmpty()) {
      if (!hasMembers(c)) {
        c.addComment("collection " + text(e, "idShort").orElse(c.name)
            + " has no elements in the input" + MEMBERS_UNKNOWN);
      }
    } else {
      membersKnown(c);
      members(c, occ, e.path("value"), path);
    }
    return c;
  }

  /** Whether a class has attributes, methods, or associations from it. */
  private boolean hasMembers(CdClass c) {
    return !c.attributes().isEmpty() || !c.methods().isEmpty()
        || cd.associations().stream().anyMatch(a -> a.left.equals(c));
  }

  /**
   * Removes the comment and the note that the members of a class are unknown, once an
   * occurrence with elements is merged into it; an empty occurrence translated before it must
   * not leave them behind.
   */
  private void membersKnown(CdClass c) {
    c.comments.removeIf(x -> x.endsWith(MEMBERS_UNKNOWN));
    cd.warnings.removeIf(w -> w.endsWith(" members of element class " + c.name + " unknown"));
  }

  /**
   * Entity type, the global asset id of self-managed entities, specific asset ids where an
   * entity states them, and the statements.
   *
   * <p>Since metamodel V3.1, {@code entityType} is optional. Without it, the class carries no
   * {@code entityType} stereotype, and a {@code globalAssetId} becomes an attribute only if the
   * entity states one.
   *
   * <p>Merged entities with different entity types keep the first one; the others are
   * reported.
   */
  private void entityMembers(CdClass c, int occ, JsonNode e, String path) {
    Optional<String> entityType = text(e, "entityType");
    entityType.ifPresent(t -> {
      Optional<String> first = c.stereotypes.stream()
          .filter(s -> "entityType".equals(s.key())).map(Stereotype::value).findFirst();
      if (first.isEmpty()) {
        c.addStereotype(Stereotype.of("entityType", t));
      } else if (!first.get().equals(t)) {
        cd.warn(c.name + ": " + text(e, "idShort").orElse("entity") + " is a " + t
            + ", merged with " + first.get() + "; keeping entityType=\"" + first.get() + "\"");
      }
    });
    if (entityType.map("SelfManagedEntity"::equals)
        .orElseGet(() -> text(e, "globalAssetId").isPresent())) {
      ctx.attribute(c, occ, null, "globalAssetId", "String", Card.ONE);
    }
    if (!e.path("specificAssetIds").isEmpty()) {
      ctx.attribute(c, occ, null, "specificAssetIds", SPECIFIC_ASSET_IDS, Card.ONE);
    }
    members(c, occ, e.path("statements"), path);
  }

  /**
   * Capability: a class of its own (merged by semanticId), so that relationships, e.g. from a
   * capability to a skill, can be resolved to it.
   */
  private CdClass capabilityClass(JsonNode e, String path) {
    CdClass c = ctx.classFor(ctx.typeKey(e, TypeKey.path(path)), idShort(e),
        ctx.parentNameOf(path));
    c.addStereotype(Stereotype.of("capability"));
    ctx.annotateType(c, e);
    ctx.register(path, c);
    c.nextOccurrence();
    return c;
  }

  // ---------------------------------------------------------------------------------------------
  // Lists
  // ---------------------------------------------------------------------------------------------

  /** SubmodelElementList: composition, attribute or association depending on the item type. */
  private void list(CdClass owner, int occ, JsonNode list, String path, Card card) {
    String elementType = text(list, "typeValueListElement").orElse("?");
    switch (elementType) {
      case "SubmodelElementCollection", "Entity" -> structuredList(owner, occ, list, path, card);
      case "Property", "MultiLanguageProperty", "File", "Blob", "Range" -> {
        JsonNode items = list.path("value");
        JsonNode proto = items.isEmpty() ? AasJson.syntheticListItem(list) : items.get(0);
        member(owner, occ, AasJson.withIdShort(proto, idShort(list)), path, Card.MANY);
      }
      case "SubmodelElementList" ->
          // the items are lists: listItemType yields List<T>, the attribute is List<List<T>>
          ctx.attribute(owner, occ, list, idShort(list),
              listItemType(list, path, idShort(list), owner.name), Card.MANY);
      case "ReferenceElement", "RelationshipElement", "AnnotatedRelationshipElement" ->
          referenceList(owner, occ, list, path, elementType);
      default -> {
        owner.addComment("list " + idShort(list) + " of " + elementType + " (not translated)");
        cd.warn(owner.name + "." + idShort(list) + ": list of " + elementType
            + " not translated");
      }
    }
  }

  /** List of collections or entities: composition to the shared element class. */
  private void structuredList(CdClass owner, int occ, JsonNode list, String path, Card card) {
    boolean mayBeEmpty = card.allowsZero() || list.path("value").isEmpty();
    for (JsonNode item : list.path("value")) {
      mayBeEmpty |= cardinality(item, Card.MANY).allowsZero();
    }
    CdClass child = listElementClass(list, path, idShort(list), owner.name);
    Association a = ctx.compose(owner, occ, child, idShort(list),
        mayBeEmpty ? Card.MANY : Card.SOME);
    a.setOrdered(list.path("orderRelevant").asBoolean(true));
  }

  /** List of references or relationships: each item is translated like a single element. */
  private void referenceList(CdClass owner, int occ, JsonNode list, String path,
      String elementType) {
    JsonNode items = list.path("value");
    if (items.isEmpty()) {
      owner.addComment(elementType + " list " + idShort(list) + " without elements");
      cd.warn(owner.name + "." + idShort(list) + ": empty list of " + elementType + " ignored");
    }
    for (int i = 0; i < items.size(); i++) {
      member(owner, occ, AasJson.withIdShort(items.get(i), idShort(list)), childPath(path, i),
          Card.MANY);
    }
  }

  /**
   * The class shared by all collection or entity items of a list. It is identified by
   * semanticIdListElement, the semanticId of the first item, or the path of the list, and named
   * after the concept description of that semanticId, its last segment, or the singular of the
   * list's idShort.
   *
   * @param list the SubmodelElementList
   * @param path its element path
   * @param idShort its idShort
   * @param ownerName name of the owning class, used on name clashes
   * @return the element class
   */
  CdClass listElementClass(JsonNode list, String path, String idShort, String ownerName) {
    JsonNode items = list.path("value");
    Optional<String> sem = lastKeyValue(list.path("semanticIdListElement"))
        .or(() -> items.isEmpty() ? Optional.empty() : semanticId(items.get(0)));
    TypeKey sharedKey = sem.filter(x -> ctx.options().mergeBySemanticId())
        .map(TypeKey::semantic).orElse(TypeKey.path(childPath(path, "*")));
    String name = sem.flatMap(ctx.concepts()::idShort)
        .or(() -> sem.flatMap(Naming::nameFromSemanticId)).orElse(Naming.singular(idShort));
    CdClass child = null;
    for (int i = 0; i < items.size(); i++) {
      child = structuredClass(items.get(i), childPath(path, i), name, sharedKey);
    }
    if (child == null) {
      child = ctx.classFor(sharedKey, name, ownerName);
      boolean entities = "Entity".equals(text(list, "typeValueListElement").orElse(""));
      child.addStereotype(Stereotype.of(entities ? "entity" : "collection"));
      ctx.semanticStereotype(child, sem);
      if (!hasMembers(child)) {
        child.addComment("list " + idShort + " has no example element" + MEMBERS_UNKNOWN);
        cd.warn(ownerName + "." + idShort + ": empty list, members of element class "
            + child.name + " unknown");
      }
    }
    return child;
  }

  /**
   * CD4Code element type of the items of a list, used for lists of lists
   * ({@code List<List<T>>}). Collection and entity items yield their shared class.
   *
   * @param list the SubmodelElementList
   * @param path its element path
   * @param idShort idShort for names and messages
   * @param ownerName name of the owning class
   * @return the item type
   */
  String listItemType(JsonNode list, String path, String idShort, String ownerName) {
    String elementType = text(list, "typeValueListElement").orElse("?");
    JsonNode items = list.path("value");
    return switch (elementType) {
      case "Property" -> ValueTypes.cdType(text(list, "valueTypeListElement")
          .or(() -> items.isEmpty() ? Optional.empty() : text(items.get(0), "valueType"))
          .orElse("xs:string"));
      case "MultiLanguageProperty" -> ctx.multiLanguageText().name;
      case "File", "Blob", "ReferenceElement" -> "String";
      case "SubmodelElementCollection", "Entity" ->
          listElementClass(list, path, idShort, ownerName).name;
      case "SubmodelElementList" -> nestedListType(items, path, idShort, ownerName);
      default -> {
        cd.warn(ownerName + "." + idShort + ": list items of type " + elementType
            + " mapped to String");
        yield "String";
      }
    };
  }

  /** {@code List<T>} for the items of a list whose items are lists. */
  private String nestedListType(JsonNode items, String path, String idShort, String ownerName) {
    if (items.isEmpty()) {
      cd.warn(ownerName + "." + idShort + ": inner list without example; item type String");
      return "List<String>";
    }
    return "List<" + CdModel.boxed(listItemType(items.get(0), childPath(path, 0), idShort,
        ownerName)) + ">";
  }

  // ---------------------------------------------------------------------------------------------
  // References and relationships (resolved after all classes exist)
  // ---------------------------------------------------------------------------------------------

  /** ReferenceElement: association if the target resolves to a class, else a String. */
  private void reference(CdClass owner, int occ, JsonNode e, Card card) {
    Optional<CdClass> target = resolve(e.path("value"));
    if (target.isPresent()) {
      String role = owner.reserveMember(memberName(idShort(e)), "ref:" + target.get().key);
      Association a = cd.addAssociation(Association.directed(owner, target.get(), role, card));
      a.seenIn(occ);
      ctx.semanticStereotype(a, semanticId(e));
    } else {
      ctx.attribute(owner, occ, e, idShort(e), "String", card)
          .addStereotype(Stereotype.of("reference"));
    }
  }

  /** RelationshipElement: named association if both ends resolve to classes, else a comment. */
  private void relationship(CdClass owner, JsonNode e) {
    String idShort = idShort(e);
    Optional<CdClass> first = resolve(e.path("first"));
    Optional<CdClass> second = resolve(e.path("second"));
    boolean derived = PlaceholderEnds.derivable(owner, e.path("first"), first,
        e.path("second"), second);
    if (derived) {
      first = Optional.of(first.orElseGet(() -> PlaceholderEnds.derive(cd, owner, true)));
      second = Optional.of(second.orElseGet(() -> PlaceholderEnds.derive(cd, owner, false)));
      cd.warn(owner.name + "." + idShort + ": relationship ends are placeholders, derived as "
          + first.get().name + " -> " + second.get().name);
    }
    if (first.isEmpty() || second.isEmpty()) {
      // since metamodel V3.1, first and second are optional
      String missing = String.join(" and ", Stream.of("first", "second")
          .filter(end -> !e.hasNonNull(end)).toList());
      owner.addComment("relationship " + idShort + ": " + describe(e.path("first")) + " -> "
          + describe(e.path("second")) + (missing.isEmpty()
              ? " (end(s) not resolvable to classes)" : " (" + missing + " not stated)"));
      cd.warn(owner.name + "." + idShort + (missing.isEmpty()
          ? ": relationship ends not resolvable to classes, kept as comment"
          : ": relationship without " + missing + " (optional since metamodel V3.1),"
              + " kept as comment"));
      return;
    }
    String role = first.get().reserveMember(memberName(idShort), "rel:" + second.get().key);
    String name = cd.associationName(memberName(idShort), first.get(), role, second.get());
    Association a = cd.addAssociation(
        Association.named(name, first.get(), second.get(), role, Card.MANY));
    ctx.semanticStereotype(a, semanticId(e));
    if (derived) {
      a.addStereotype(Stereotype.of(PlaceholderEnds.STEREOTYPE));
    }
    if ("AnnotatedRelationshipElement".equals(modelType(e))
        && !e.path("annotations").isEmpty()) {
      cd.warn(owner.name + "." + idShort + ": annotations of relationship not translated");
    }
  }

  /** Resolves a ModelReference to the class of the referenced shell, submodel or element. */
  private Optional<CdClass> resolve(JsonNode reference) {
    if (!"ModelReference".equals(text(reference, "type").orElse(""))) {
      return Optional.empty();
    }
    String path = null;
    for (JsonNode key : reference.path("keys")) {
      String type = text(key, "type").orElse("");
      String value = text(key, "value").orElse("");
      if ("AssetAdministrationShell".equals(type)) {
        return cd.classByKey(TypeKey.shell(value));
      }
      if (path == null && !"Submodel".equals(type)) {
        return Optional.empty();
      }
      path = path == null ? value : childPath(path, value);
    }
    return path == null ? Optional.empty() : ctx.classAt(path);
  }
}
