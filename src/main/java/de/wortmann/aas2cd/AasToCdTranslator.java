package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.text;
import static de.wortmann.aas2cd.Naming.typeName;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.TranslationContext.PendingOperation;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.OdModel;
import de.wortmann.aas2cd.model.TypeKey;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Translates AAS V3.0 environments (JSON tree, see {@link AasLoader}) into a CD4Code class
 * diagram.
 *
 * <p>The translation abstracts from values to types: submodels, collections, entities,
 * capabilities and the elements of lists of collections/entities become classes; properties and
 * other data elements become attributes; containment becomes composition; resolvable references
 * and relationships become associations; operations become methods; value lists become enums.
 * Classes are identified by their semanticId, so that equal semantics in different places,
 * instances or files yield one class whose members are the union of all occurrences.
 *
 * <p>Submodel templates ({@code kind = Template}) define types. An instance submodel with the
 * semanticId of a template does not change the type; it is checked against the template
 * ({@link InstanceChecker}) and deviations are reported as notes. Instances without template
 * define the type themselves. With {@link Options#mergeInstances()} instances are merged into
 * the template's class as before.
 *
 * <p>The translation runs in phases: (1) submodels and their elements
 * ({@link ElementTranslator}), (2) shells ({@link ShellTranslator}), (3) operations
 * ({@link OperationTranslator}), which may reuse the classes of phase 1, (4) references and
 * relationships ({@link RelationshipTranslator}), which need all classes, and
 * (5) relaxing members that occur only in some occurrences of a merged class. The state of a run
 * lives in a {@link TranslationContext}, so a translator can be used for several diagrams. See
 * README.md for the complete mapping.
 */
public final class AasToCdTranslator {

  /**
   * Translation options.
   *
   * @param includeShells translate asset administration shells into classes
   * @param semanticIdStereotypes add {@code <<semanticId="...">>} stereotypes
   * @param mergeBySemanticId identify classes by semanticId (else by element path)
   * @param documentation add documentation: descriptions and IEC 61360 definitions as comments,
   *     display names and IEC 61360 unit, data type and value format as stereotypes
   * @param mergeInstances merge instance submodels into the class of their template instead of
   *     checking them against it
   */
  public record Options(boolean includeShells, boolean semanticIdStereotypes,
      boolean mergeBySemanticId, boolean documentation, boolean mergeInstances) {

    /**
     * Options that check instances against their templates.
     *
     * @param includeShells translate asset administration shells into classes
     * @param semanticIdStereotypes add {@code <<semanticId="...">>} stereotypes
     * @param mergeBySemanticId identify classes by semanticId (else by element path)
     * @param documentation add documentation (see {@link Options})
     */
    public Options(boolean includeShells, boolean semanticIdStereotypes,
        boolean mergeBySemanticId, boolean documentation) {
      this(includeShells, semanticIdStereotypes, mergeBySemanticId, documentation, false);
    }

    /**
     * All options enabled.
     *
     * @return the default options
     */
    public static Options defaults() {
      return new Options(true, true, true, true);
    }
  }

  /**
   * An AAS environment with a name (typically its file name) for provenance.
   *
   * @param name name shown in the header comment of the diagram
   * @param json the environment in the JSON serialization of the AAS metamodel
   */
  public record NamedEnvironment(String name, JsonNode json) {}

  private final Options options;

  /**
   * Creates a translator.
   *
   * @param options translation options
   */
  public AasToCdTranslator(Options options) {
    this.options = options;
  }

  /**
   * Translates one or more AAS environments into one class diagram.
   *
   * @param diagramName name of the class diagram (converted into an identifier)
   * @param environments the environments to translate
   * @return the class diagram
   */
  public CdModel translate(String diagramName, List<NamedEnvironment> environments) {
    return translateAll(diagramName, environments).classDiagram();
  }

  /**
   * Class diagram and, if the environments contain instance values, object diagram.
   *
   * @param classDiagram the class diagram
   * @param objectDiagram the object diagram with the values of the instance submodels; empty if
   *     no instance submodel has values
   */
  public record Translation(CdModel classDiagram, Optional<OdModel> objectDiagram) {}

  /**
   * Translates one or more AAS environments into a class diagram and, if they contain instance
   * values, an object diagram typed by it ({@link ObjectDiagramBuilder}).
   *
   * @param diagramName name of the class diagram (converted into an identifier)
   * @param environments the environments to translate
   * @return class diagram and optional object diagram
   */
  public Translation translateAll(String diagramName, List<NamedEnvironment> environments) {
    return translateAll(diagramName, null, environments);
  }

  /**
   * Like {@link #translateAll(String, List)}, with a package for both diagrams.
   *
   * @param diagramName name of the class diagram (converted into an identifier)
   * @param packageName package of the class diagram, {@code null} for none
   * @param environments the environments to translate
   * @return class diagram and optional object diagram
   */
  public Translation translateAll(String diagramName, String packageName,
      List<NamedEnvironment> environments) {
    CdModel cd = new CdModel(typeName(diagramName));
    cd.setPackageName(packageName);
    TranslationContext ctx = new TranslationContext(options, cd);
    for (NamedEnvironment env : environments) {
      cd.sources.add(env.name());
      ctx.concepts().addAll(env.json());
      for (JsonNode sm : env.json().path("submodels")) {
        text(sm, "id").ifPresent(id -> ctx.submodelsById().putIfAbsent(id, sm));
      }
    }
    EnumBuilder enums = new EnumBuilder(ctx);
    ElementTranslator elements = new ElementTranslator(ctx, enums);
    OperationTranslator operations = new OperationTranslator(ctx, elements, enums);

    translateSubmodels(ctx, elements, environments);
    if (options.includeShells()) {
      ShellTranslator shells = new ShellTranslator(ctx);
      environments.forEach(
          env -> env.json().path("assetAdministrationShells").forEach(shells::shell));
    }
    // operation variables describe a signature, not instance values: no optional empty elements
    elements.endSubmodels();
    for (PendingOperation op : ctx.pendingOperations()) {
      elements.enterOperation(op);
      operations.translate(op);
    }
    // resolution may add further tasks (references in operation result classes)
    while (!ctx.deferred().isEmpty()) {
      ctx.deferred().poll().run();
    }
    cd.classes().forEach(c -> relaxPartialMembers(cd, c));
    return new Translation(cd, new ObjectDiagramBuilder(ctx).build(environments));
  }

  /**
   * Phase 1: templates and all submodels without template become classes; instances of a
   * template are checked against it afterwards (unless instances are merged). The id of a
   * checked instance is registered for the template's class, so that shells and references
   * still resolve to it.
   */
  private void translateSubmodels(TranslationContext ctx, ElementTranslator elements,
      List<NamedEnvironment> environments) {
    Map<TypeKey, JsonNode> templates = new LinkedHashMap<>();
    environments.forEach(env -> env.json().path("submodels").forEach(sm -> {
      if (isTemplate(sm)) {
        templates.putIfAbsent(submodelKey(ctx, sm), sm);
      }
    }));
    List<JsonNode> instances = new ArrayList<>();
    environments.forEach(env -> env.json().path("submodels").forEach(sm -> {
      boolean hasTemplate = templates.containsKey(submodelKey(ctx, sm));
      if (!isTemplate(sm) && hasTemplate && !options.mergeInstances()) {
        instances.add(sm);
      } else {
        // an instance with template (merged into the template's class) does not define its type
        elements.submodel(sm, !isTemplate(sm) && !hasTemplate);
      }
    }));
    InstanceChecker checker = new InstanceChecker(ctx.cd());
    for (JsonNode instance : instances) {
      TypeKey key = submodelKey(ctx, instance);
      checker.check(templates.get(key), instance);
      ctx.cd().classByKey(key).ifPresent(c -> ctx.register(text(instance, "id").orElse("?"), c));
    }
  }

  /** Whether a submodel is a template; submodels without {@code kind} are instances. */
  private static boolean isTemplate(JsonNode submodel) {
    return "Template".equals(text(submodel, "kind").orElse("Instance"));
  }

  /** The key of a submodel's class, as used by {@link ElementTranslator#submodel}. */
  private static TypeKey submodelKey(TranslationContext ctx, JsonNode submodel) {
    return ctx.typeKey(submodel, TypeKey.submodel(text(submodel, "id").orElse("?")));
  }

  /**
   * A member that occurs in some, but not all, occurrences of a merged class is optional: its
   * lower bound becomes 0.
   */
  private static void relaxPartialMembers(CdModel cd, CdClass c) {
    if (c.occurrences() < 2) {
      return;
    }
    for (Attribute a : c.attributes().values()) {
      if (a.seen() < c.occurrences()) {
        a.widenCard(Card.OPTIONAL);
      }
    }
    for (Association a : cd.associations()) {
      if (a.left.equals(c) && a.seen() > 0 && a.seen() < c.occurrences()) {
        a.widenRightCard(Card.OPTIONAL);
      }
    }
  }
}
