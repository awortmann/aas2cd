package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.semanticId;
import static de.wortmann.aas2cd.Naming.memberName;
import static de.wortmann.aas2cd.Naming.typeName;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.ConceptDescriptions.Concept;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Annotated;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.CdModel.CdEnum;
import de.wortmann.aas2cd.model.CdModel.Stereotype;
import de.wortmann.aas2cd.model.TypeKey;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * State of one translation run and the building blocks shared by the element, enum and
 * operation translators: identification and naming of types, attributes, compositions, and
 * annotations (semanticId, qualifiers, documentation).
 *
 * <p>A new context is created for every call of {@link AasToCdTranslator#translate}, so that
 * translator instances can be reused.
 *
 * <p>Elements are addressed by paths: the id of their submodel followed by the idShorts (or
 * list indices) of the containing elements, separated by {@value #PATH_SEPARATOR}.
 */
final class TranslationContext {

  /** Separator of the segments of an element path. */
  static final char PATH_SEPARATOR = '|';

  /**
   * An operation found in phase 1, translated in phase 3.
   *
   * @param owner the class that contains the operation
   * @param operation the Operation element
   * @param path its element path
   * @param inTemplate whether the operation belongs to a template submodel (only templates state
   *     a valueId)
   */
  record PendingOperation(CdClass owner, JsonNode operation, String path, boolean inTemplate) {}

  private static final int COMMENT_WIDTH = 100;

  private final AasToCdTranslator.Options options;
  private final CdModel cd;
  private final ConceptDescriptions concepts = new ConceptDescriptions();
  private final Map<String, JsonNode> submodelsById = new HashMap<>();
  private final Map<String, CdClass> classOfPath = new HashMap<>();
  private final List<PendingOperation> pendingOperations = new ArrayList<>();
  private final Deque<Runnable> deferred = new ArrayDeque<>();

  /**
   * Creates the context of one translation run.
   *
   * @param options translation options
   * @param cd the (empty) class diagram to fill
   */
  TranslationContext(AasToCdTranslator.Options options, CdModel cd) {
    this.options = options;
    this.cd = cd;
  }

  /**
   * The translation options.
   *
   * @return the options
   */
  AasToCdTranslator.Options options() {
    return options;
  }

  /**
   * The class diagram being filled.
   *
   * @return the class diagram
   */
  CdModel cd() {
    return cd;
  }

  /**
   * The concept descriptions of all input environments.
   *
   * @return the index
   */
  ConceptDescriptions concepts() {
    return concepts;
  }

  /**
   * Submodels of all input environments by id, to resolve the submodel references of shells.
   *
   * @return the mutable index
   */
  Map<String, JsonNode> submodelsById() {
    return submodelsById;
  }

  /**
   * Operations to translate after all classes exist.
   *
   * @return the mutable list
   */
  List<PendingOperation> pendingOperations() {
    return pendingOperations;
  }

  /**
   * Work to do after all classes exist (resolving references and relationships). Tasks may add
   * further tasks, hence a queue.
   *
   * @return the mutable queue
   */
  Deque<Runnable> deferred() {
    return deferred;
  }

  // ---------------------------------------------------------------------------------------------
  // Paths
  // ---------------------------------------------------------------------------------------------

  /**
   * Path of a child element.
   *
   * @param path path of the parent
   * @param segment idShort or index of the child
   * @return the child's path
   */
  static String childPath(String path, Object segment) {
    return path + PATH_SEPARATOR + segment;
  }

  /**
   * Records which class represents the element at {@code path}, for resolving references.
   *
   * @param path element path
   * @param c the class
   */
  void register(String path, CdClass c) {
    classOfPath.put(path, c);
  }

  /**
   * The class representing the element at {@code path}.
   *
   * @param path element path
   * @return the class, if the element became one
   */
  Optional<CdClass> classAt(String path) {
    return Optional.ofNullable(classOfPath.get(path));
  }

  /**
   * Name of the class owning the element at {@code path}, used to disambiguate names.
   *
   * @param path element path
   * @return the owner's class name, or {@code null}
   */
  String parentNameOf(String path) {
    int cut = path.lastIndexOf(PATH_SEPARATOR);
    return cut < 0 ? null : classAt(path.substring(0, cut)).map(c -> c.name).orElse(null);
  }

  // ---------------------------------------------------------------------------------------------
  // Types
  // ---------------------------------------------------------------------------------------------

  /**
   * Identity of a type: its semanticId if merging is enabled and there is one, else the fallback.
   *
   * @param element an AAS element
   * @param fallback key without semanticId
   * @return the key
   */
  TypeKey typeKey(JsonNode element, TypeKey fallback) {
    if (options.mergeBySemanticId()) {
      Optional<String> sem = semanticId(element);
      if (sem.isPresent()) {
        return TypeKey.semantic(sem.get());
      }
    }
    return fallback;
  }

  /**
   * The class with the given key, or a new one with a unique name derived from the hint.
   *
   * @param key identity of the class
   * @param preferredName name hint, converted into an identifier
   * @param parentName name of the owner, used as prefix on a name clash; may be null
   * @return the class
   */
  CdClass classFor(TypeKey key, String preferredName, String parentName) {
    return cd.classByKey(key)
        .orElseGet(() -> cd.createClass(key, uniqueTypeName(preferredName, parentName)));
  }

  /**
   * A type name not yet used by a class or enum: the preferred name, else prefixed with the
   * parent's name, else numbered.
   *
   * @param preferredName name hint
   * @param parentName name of the owner; may be null
   * @return the unique type name
   */
  String uniqueTypeName(String preferredName, String parentName) {
    String base = typeName(preferredName);
    String name = base;
    if (cd.isTypeNameTaken(name) && parentName != null) {
      name = typeName(parentName) + base;
    }
    for (int i = 2; cd.isTypeNameTaken(name); i++) {
      name = base + i;
    }
    return name;
  }

  /**
   * Data type for the values of MultiLanguageProperties (language code to text). It names the
   * AAS concept (a set of language-tagged strings) instead of a bare
   * {@code Optional<Map<String, String>>}.
   *
   * @return the class {@code MultiLanguageText}, created on first use
   */
  CdClass multiLanguageText() {
    TypeKey key = TypeKey.builtin("MultiLanguageText");
    Optional<CdClass> existing = cd.classByKey(key);
    if (existing.isPresent()) {
      return existing.get();
    }
    CdClass c = classFor(key, "MultiLanguageText", null);
    c.addStereotype(Stereotype.of("datatype"));
    c.addAttribute("texts", "Map<String, String>", Card.ONE);
    return c;
  }

  /**
   * An enum of fixed values that the AAS metamodel defines, shared by all elements that use
   * it, e.g. {@code EventDirection} with {@code INPUT} and {@code OUTPUT}.
   *
   * @param name enum name
   * @param values the AAS values, in order
   * @return the enum, created on first use
   */
  CdEnum sharedEnum(String name, String... values) {
    TypeKey key = TypeKey.builtin(name);
    Optional<CdEnum> existing = cd.enumByKey(key);
    if (existing.isPresent()) {
      return existing.get();
    }
    CdEnum en = cd.createEnum(key, uniqueTypeName(name, null));
    for (String value : values) {
      en.addConstant(Naming.enumConstant(value), value);
    }
    return en;
  }

  // ---------------------------------------------------------------------------------------------
  // Members
  // ---------------------------------------------------------------------------------------------

  /**
   * Adds or merges an attribute. Merging widens the multiplicity; conflicting types fall back
   * to {@code String}. The attribute is annotated with the semanticId, qualifiers and IEC 61360
   * information of {@code e} (if not null).
   *
   * @param owner the class
   * @param occ the occurrence of the class being translated
   * @param e the AAS element, or null for attributes the translator adds itself
   * @param idShort idShort the attribute name is derived from
   * @param baseType element type
   * @param card multiplicity
   * @return the attribute
   */
  Attribute attribute(CdClass owner, int occ, JsonNode e, String idShort, String baseType,
      Card card) {
    String name = owner.reserveMember(memberName(idShort),
        CdClass.ATTRIBUTE_IDENTITY + idShort);
    Attribute a = owner.attributes().get(name);
    if (a == null) {
      a = owner.addAttribute(new Attribute(name, baseType, card));
    } else {
      a.widenCard(card);
      String before = a.baseType();
      if (a.mergeType(baseType)) {
        cd.warn(owner.name + "." + name + ": conflicting types " + before + " and "
            + baseType + "; using String");
      }
    }
    a.seenIn(occ);
    if (e != null) {
      annotateMember(a, e);
    }
    return a;
  }

  /**
   * Adds or widens the composition from {@code owner} to {@code child}; the role is named after
   * the idShort (or the child class).
   *
   * @param owner the whole
   * @param occ the occurrence of the owner being translated
   * @param child the part
   * @param idShort idShort for the role name; may be null
   * @param card multiplicity of the part
   * @return the composition
   */
  Association compose(CdClass owner, int occ, CdClass child, String idShort, Card card) {
    String role = owner.reserveMember(memberName(idShort != null ? idShort : child.name),
        "comp:" + child.key);
    Association a = cd.addAssociation(Association.composition(owner, child, role, card));
    a.seenIn(occ);
    return a;
  }

  // ---------------------------------------------------------------------------------------------
  // Annotations: semanticId, qualifiers, documentation
  // ---------------------------------------------------------------------------------------------

  /**
   * Stereotypes and documentation of a class or enum: semanticId and supplemental semanticIds,
   * qualifiers, description and definition, display name.
   *
   * @param target the annotated element
   * @param e the AAS element it was translated from
   */
  void annotateType(Annotated target, JsonNode e) {
    semanticStereotype(target, semanticId(e));
    if (options.semanticIdStereotypes()) {
      List<String> supplemental = new ArrayList<>();
      e.path("supplementalSemanticIds")
          .forEach(r -> AasJson.lastKeyValue(r).ifPresent(supplemental::add));
      if (!supplemental.isEmpty()) {
        target.addStereotype(
            Stereotype.of("supplementalSemanticIds", String.join(", ", supplemental)));
      }
    }
    Qualifiers.stereotypes(e).forEach(target::addStereotype);
    if (options.documentation()) {
      target.documentIfUndocumented(documentation(e));
      if (!target.hasStereotypeKey("displayName")) {
        displayNameStereotypes(e).forEach(target::addStereotype);
      }
    }
  }

  /**
   * Stereotypes and documentation of an attribute or method: those of {@link #annotateType},
   * plus the IEC 61360 unit, unit id, data type, value format, preferred and short name, symbol
   * and level type.
   *
   * @param member the attribute or method
   * @param e the AAS element it was translated from
   */
  void annotateMember(Annotated member, JsonNode e) {
    annotateType(member, e);
    if (options.documentation()) {
      Concept c = concepts.of(e);
      c.unit().ifPresent(u -> member.addStereotype(Stereotype.of("unit", u)));
      c.unitId().ifPresent(u -> member.addStereotype(Stereotype.of("unitId", u)));
      c.dataType().ifPresent(t -> member.addStereotype(Stereotype.of("dataType", t)));
      c.valueFormat().ifPresent(f -> member.addStereotype(Stereotype.of("valueFormat", f)));
      c.preferredName().ifPresent(n -> member.addStereotype(Stereotype.of("preferredName", n)));
      c.shortName().ifPresent(n -> member.addStereotype(Stereotype.of("shortName", n)));
      c.symbol().ifPresent(y -> member.addStereotype(Stereotype.of("symbol", y)));
      c.levelType().ifPresent(l -> member.addStereotype(Stereotype.of("levelType", l)));
    }
  }

  /**
   * Documentation of an element: its own description, then the IEC 61360 definition of its
   * concept. A definition that equals the description is left out; otherwise, if both exist, the
   * definition is marked as such. Both in the preferred language, wrapped.
   */
  private List<String> documentation(JsonNode e) {
    Optional<String> description = AasJson.langString(e.path("description"));
    Optional<String> definition = concepts.of(e).definition();
    List<String> lines = new ArrayList<>();
    description.ifPresent(d -> lines.addAll(wrap(d)));
    definition.filter(d -> description.map(x -> !sameText(x, d)).orElse(true))
        .ifPresent(d -> lines.addAll(wrap(description.isPresent() ? "Definition: " + d : d)));
    return lines;
  }

  /** Equal up to case, whitespace and a final period (IDTA often copies definitions). */
  private static boolean sameText(String a, String b) {
    return normalize(a).equals(normalize(b));
  }

  private static String normalize(String s) {
    return s.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").replaceAll("[.\\s]+$", "");
  }

  /**
   * Display names as stereotypes: {@code displayName} in the preferred language (English, else
   * German, else the first), every other language as {@code displayName_<language>}, e.g.
   * {@code displayName_de} or {@code displayName_en_us}.
   */
  private static List<Stereotype> displayNameStereotypes(JsonNode e) {
    Map<String, String> names = AasJson.langStrings(e.path("displayName"));
    Optional<String> preferred = AasJson.preferredLanguage(names);
    List<Stereotype> result = new ArrayList<>();
    preferred.ifPresent(p -> result.add(Stereotype.of("displayName", names.get(p))));
    names.forEach((language, name) -> {
      if (!language.equals(preferred.orElse(null))) {
        result.add(Stereotype.of("displayName_" + language.replaceAll("[^a-z0-9]", "_"), name));
      }
    });
    return result;
  }

  /**
   * Adds {@code <<semanticId="...">>} unless semanticId stereotypes are switched off.
   *
   * @param target the annotated element
   * @param semanticId the semanticId, may be empty
   */
  void semanticStereotype(Annotated target, Optional<String> semanticId) {
    if (options.semanticIdStereotypes()) {
      semanticId.ifPresent(s -> target.addStereotype(Stereotype.of("semanticId", s)));
    }
  }

  /**
   * Splits a definition into comment lines of at most about 100 characters.
   *
   * @param text a single-line text
   * @return the lines
   */
  static List<String> wrap(String text) {
    List<String> lines = new ArrayList<>();
    StringBuilder line = new StringBuilder();
    for (String word : text.split(" ")) {
      if (line.length() > 0 && line.length() + 1 + word.length() > COMMENT_WIDTH) {
        lines.add(line.toString());
        line.setLength(0);
      }
      line.append(line.length() > 0 ? " " : "").append(word);
    }
    if (line.length() > 0) {
      lines.add(line.toString());
    }
    return lines;
  }
}
