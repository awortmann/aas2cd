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

import java.util.List;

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
 * <p>The translation runs in phases: (1) submodels and their elements
 * ({@link ElementTranslator}), (2) shells, (3) operations ({@link OperationTranslator}), which may
 * reuse the classes of phase 1, (4) references and relationships, which need all classes, and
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
   */
  public record Options(boolean includeShells, boolean semanticIdStereotypes,
      boolean mergeBySemanticId, boolean documentation) {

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
    CdModel cd = new CdModel(typeName(diagramName));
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

    environments.forEach(env -> env.json().path("submodels").forEach(elements::submodel));
    if (options.includeShells()) {
      environments.forEach(
          env -> env.json().path("assetAdministrationShells").forEach(elements::shell));
    }
    for (PendingOperation op : ctx.pendingOperations()) {
      operations.translate(op);
    }
    // resolution may add further tasks (references in operation result classes)
    while (!ctx.deferred().isEmpty()) {
      ctx.deferred().poll().run();
    }
    cd.classes().forEach(c -> relaxPartialMembers(cd, c));
    return cd;
  }

  /**
   * A member that occurs in some, but not all, occurrences of a merged class is optional: its
   * lower bound becomes 0.
   */
  private static void relaxPartialMembers(CdModel cd, CdClass c) {
    if (c.occurrences < 2) {
      return;
    }
    for (Attribute a : c.attributes.values()) {
      if (a.seen() < c.occurrences) {
        a.card = a.card.widen(Card.OPTIONAL);
      }
    }
    for (Association a : cd.associations()) {
      if (a.left.equals(c) && a.seen() > 0 && a.seen() < c.occurrences) {
        a.rightCard = a.rightCard.widen(Card.OPTIONAL);
      }
    }
  }
}
