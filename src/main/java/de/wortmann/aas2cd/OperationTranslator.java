package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.modelType;
import static de.wortmann.aas2cd.AasJson.text;
import static de.wortmann.aas2cd.Naming.memberName;
import static de.wortmann.aas2cd.Naming.typeName;
import static de.wortmann.aas2cd.Qualifiers.cardinality;
import static de.wortmann.aas2cd.TranslationContext.childPath;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.TranslationContext.PendingOperation;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.CdModel.Method;
import de.wortmann.aas2cd.model.CdModel.Parameter;
import de.wortmann.aas2cd.model.CdModel.Stereotype;
import de.wortmann.aas2cd.model.TypeKey;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Translates AAS Operations into CD4Code methods. Runs after all classes exist, so that
 * collections used as operation variables can reuse them.
 *
 * <p>Input and inoutput variables become parameters. The return type is that of the single
 * output variable; several outputs, a Range output, or any inoutput variables yield a result
 * class {@code <Operation>Result}.
 */
final class OperationTranslator {

  /** A CD4Code type: base type and multiplicity; a null base type means {@code void}. */
  private record TypeRef(String baseType, Card card) {
    static final TypeRef VOID = new TypeRef(null, Card.ONE);
  }

  private final TranslationContext ctx;
  private final ElementTranslator elements;
  private final EnumBuilder enums;

  /**
   * Creates an operation translator.
   *
   * @param ctx the translation context
   * @param elements translator for result classes and collection parameters
   * @param enums builder for enum-typed parameters
   */
  OperationTranslator(TranslationContext ctx, ElementTranslator elements, EnumBuilder enums) {
    this.ctx = ctx;
    this.elements = elements;
    this.enums = enums;
  }

  /**
   * Adds the method for an operation to its owner. A second occurrence with a different
   * signature is kept as comment and reported.
   *
   * @param pending the operation and its owner
   */
  void translate(PendingOperation pending) {
    CdClass owner = pending.owner();
    JsonNode op = pending.operation();
    String idShort = text(op, "idShort").orElse("operation");
    Set<String> usedNames = new HashSet<>();
    List<Parameter> parameters = new ArrayList<>();
    for (String kind : List.of("inputVariables", "inoutputVariables")) {
      for (JsonNode variable : op.path(kind)) {
        parameters.addAll(parametersFor(variable.path("value"),
            childPath(pending.path(), kind), usedNames, owner.name));
      }
    }
    TypeRef result = returnType(owner, op, idShort, pending.path());
    Method m = new Method(memberName(idShort), result.baseType(), result.card(), parameters);
    ctx.annotateMember(m, op);
    List<String> inouts = variableNames(op, "inoutputVariables");
    if (!inouts.isEmpty()) {
      m.addStereotype(Stereotype.of("inout", String.join(", ", inouts)));
    }
    addMethod(owner, idShort, m);
  }

  /** Adds the method, or reports a conflicting signature of an already merged occurrence. */
  private void addMethod(CdClass owner, String idShort, Method m) {
    Method existing = owner.methods.putIfAbsent(m.name, m);
    if (existing != null && !existing.signature().equals(m.signature())) {
      owner.addComment("operation " + idShort + " also occurs as " + m.signature());
      ctx.cd().warn(owner.name + "." + idShort + ": conflicting signatures "
          + existing.signature() + " and " + m.signature() + "; keeping the first");
    }
  }

  /** idShorts of the variables of one kind. */
  private static List<String> variableNames(JsonNode op, String kind) {
    List<String> names = new ArrayList<>();
    op.path(kind).forEach(v -> names.add(text(v.path("value"), "idShort").orElse("?")));
    return names;
  }

  /**
   * {@code void} without results; the type of a single output; else a result class holding all
   * outputs and inoutputs.
   */
  private TypeRef returnType(CdClass owner, JsonNode op, String idShort, String path) {
    List<JsonNode> results = new ArrayList<>();
    op.path("outputVariables").forEach(v -> results.add(v.path("value")));
    boolean hasInouts = !op.path("inoutputVariables").isEmpty();
    op.path("inoutputVariables").forEach(v -> results.add(v.path("value")));
    if (results.isEmpty()) {
      return TypeRef.VOID;
    }
    if (results.size() == 1 && !hasInouts && !"Range".equals(modelType(results.get(0)))) {
      return typeOf(results.get(0), childPath(path, "outputVariables"), owner.name);
    }
    CdClass result = ctx.classFor(TypeKey.operationResult(owner.key, idShort),
        typeName(idShort) + "Result", owner.name);
    result.addStereotype(Stereotype.of("operationResult"));
    int occ = result.nextOccurrence();
    for (JsonNode e : results) {
      elements.member(result, occ, e,
          childPath(childPath(path, "result"), text(e, "idShort").orElse("?")), Card.ONE);
    }
    return new TypeRef(result.name, Card.ONE);
  }

  /** Parameters for one operation variable; a Range yields two parameters (min, max). */
  private List<Parameter> parametersFor(JsonNode e, String path, Set<String> usedNames,
      String ownerName) {
    String idShort = text(e, "idShort").orElse("arg");
    if ("Range".equals(modelType(e))) {
      String type = ValueTypes.cdType(text(e, "valueType").orElse("xs:string"));
      Card card = cardinality(e, Card.ONE);
      return List.of(new Parameter(freshName(idShort + "Min", usedNames), type, card),
          new Parameter(freshName(idShort + "Max", usedNames), type, card));
    }
    TypeRef t = typeOf(e, path, ownerName);
    return List.of(new Parameter(freshName(idShort, usedNames), t.baseType(), t.card()));
  }

  /** Member name for a parameter, numbered if it is already used in the same method. */
  private static String freshName(String idShort, Set<String> usedNames) {
    String base = memberName(idShort);
    String name = base;
    for (int i = 2; !usedNames.add(name); i++) {
      name = base + i;
    }
    return name;
  }

  /**
   * CD4Code type of an operation variable. Properties with a value list use its enum;
   * collections and entities reuse an existing class (see {@link #variableClass}).
   */
  private TypeRef typeOf(JsonNode e, String path, String ownerName) {
    String idShort = text(e, "idShort").orElse("arg");
    Card card = cardinality(e, Card.ONE);
    return switch (modelType(e)) {
      case "Property" -> {
        String vt = text(e, "valueType").orElse("xs:string");
        yield new TypeRef(enums.enumFor(e, idShort, vt, childPath(path, idShort), ownerName)
            .map(en -> en.name).orElse(ValueTypes.cdType(vt)), card);
      }
      case "MultiLanguageProperty" -> new TypeRef(ctx.multiLanguageText().name, card);
      case "File", "Blob", "ReferenceElement" -> new TypeRef("String", card);
      case "SubmodelElementCollection", "Entity" ->
          new TypeRef(variableClass(e, path, idShort).name, card);
      case "SubmodelElementList" -> listType(e, path, idShort, ownerName);
      default -> {
        ctx.cd().warn("operation variable " + idShort + ": " + modelType(e)
            + " mapped to Object");
        yield new TypeRef("Object", card);
      }
    };
  }

  /** {@code List<T>} for a list variable; collection items reuse an existing class. */
  private TypeRef listType(JsonNode list, String path, String idShort, String ownerName) {
    String elementType = text(list, "typeValueListElement").orElse("?");
    if ("SubmodelElementCollection".equals(elementType) || "Entity".equals(elementType)) {
      JsonNode items = list.path("value");
      JsonNode proto = items.isEmpty() ? AasJson.syntheticListItem(list) : items.get(0);
      return new TypeRef(variableClass(proto, childPath(childPath(path, idShort), "*"),
          Naming.singular(idShort)).name, Card.MANY);
    }
    return new TypeRef(elements.listItemType(list, childPath(path, idShort), idShort,
        ownerName), Card.MANY);
  }

  /**
   * Class of a collection or entity used as operation variable: the class with the same
   * semanticId, else a collection or entity class with the same name (templates often give
   * operation variables no or a wrong semanticId), else a new class. Reusing a class does not
   * count as an occurrence of it.
   */
  private CdClass variableClass(JsonNode e, String path, String nameHint) {
    Optional<CdClass> bySemantics = ctx.cd().classByKey(ctx.typeKey(e, TypeKey.path(path)));
    if (bySemantics.isPresent()) {
      return bySemantics.get();
    }
    Optional<CdClass> byName = ctx.cd().classByName(typeName(nameHint))
        .filter(c -> c.hasStereotype("collection") || c.hasStereotype("entity"));
    if (byName.isPresent()) {
      ctx.cd().warn("operation variable " + nameHint + ": no class with its semanticId, "
          + "reusing class " + byName.get().name + " of the same name");
      return byName.get();
    }
    return elements.structuredClass(e, path, nameHint, null);
  }
}
