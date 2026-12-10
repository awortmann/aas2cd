package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.modelType;
import static de.wortmann.aas2cd.AasJson.semanticId;
import static de.wortmann.aas2cd.AasJson.text;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Card;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Checks an instance submodel against the submodel template with the same semanticId and
 * reports deviations as translation notes. The instance does not change the type: the class
 * comes from the template alone.
 *
 * <p>Instance elements are matched to template elements by semanticId, else by idShort.
 * Matching by semanticId first is needed because templates allow renamed elements
 * ({@code EditIdShort}), e.g. an {@code ArbitraryProperty} that becomes {@code RatedVoltage}.
 * The check reports:
 *
 * <ul>
 *   <li>elements that are not part of the template,</li>
 *   <li>elements with a different element type than in the template,</li>
 *   <li>mandatory template elements ({@code One}, {@code OneToMany}) that are missing,</li>
 *   <li>elements that occur more often than their cardinality allows.</li>
 * </ul>
 *
 * <p>Collections, entities and the collection items of lists are checked recursively.
 */
final class InstanceChecker {

  private final CdModel cd;

  /**
   * Creates a checker that reports to the notes of a class diagram.
   *
   * @param cd the class diagram receiving the notes
   */
  InstanceChecker(CdModel cd) {
    this.cd = cd;
  }

  /**
   * Checks an instance submodel against its template.
   *
   * @param template the submodel template
   * @param instance the instance submodel with the same semanticId
   */
  void check(JsonNode template, JsonNode instance) {
    String label = "Instance " + text(instance, "id").orElse("?");
    compare(template.path("submodelElements"), instance.path("submodelElements"), label, "");
  }

  /** Compares the elements of one container (submodel, collection, entity, list item). */
  private void compare(JsonNode templateElements, JsonNode instanceElements, String label,
      String path) {
    Map<JsonNode, Integer> occurrences = new IdentityHashMap<>();
    for (JsonNode element : instanceElements) {
      String where = qualify(path, text(element, "idShort").orElse("?"));
      Optional<JsonNode> counterpart = match(templateElements, element);
      if (counterpart.isEmpty()) {
        cd.warn(label + ": " + where + " is not part of the template");
      } else if (!modelType(counterpart.get()).equals(modelType(element))) {
        cd.warn(label + ": " + where + " is a " + modelType(element) + ", the template has a "
            + modelType(counterpart.get()));
      } else {
        occurrences.merge(counterpart.get(), 1, Integer::sum);
        compareChildren(counterpart.get(), element, label, where);
      }
    }
    for (JsonNode templateElement : templateElements) {
      checkOccurrences(templateElement, occurrences.getOrDefault(templateElement, 0), label,
          qualify(path, text(templateElement, "idShort").orElse("?")));
    }
  }

  /** Missing mandatory elements and elements that occur too often. */
  private void checkOccurrences(JsonNode templateElement, int count, String label,
      String where) {
    Card card = Qualifiers.cardinality(templateElement, Card.ONE);
    if (count == 0 && !card.allowsZero()) {
      cd.warn(label + ": " + where + " is missing (cardinality " + card.text + ")");
    } else if (count > 1 && !card.allowsMany()) {
      cd.warn(label + ": " + where + " occurs " + count + " times (cardinality " + card.text
          + ")");
    }
  }

  /** Recursion into collections, entities and the collection items of lists. */
  private void compareChildren(JsonNode template, JsonNode instance, String label,
      String where) {
    switch (modelType(template)) {
      case "SubmodelElementCollection" ->
          compare(template.path("value"), instance.path("value"), label, where);
      case "Entity" ->
          compare(template.path("statements"), instance.path("statements"), label, where);
      case "SubmodelElementList" -> compareListItems(template, instance, label, where);
      default -> {
        // data elements have no children
      }
    }
  }

  /** Each collection item of an instance list is compared with the template's example item. */
  private void compareListItems(JsonNode template, JsonNode instance, String label,
      String where) {
    JsonNode prototypes = template.path("value");
    if (prototypes.isEmpty() || !prototypes.get(0).has("value")
        || !prototypes.get(0).path("value").isArray()) {
      return;
    }
    JsonNode prototype = prototypes.get(0).path("value");
    JsonNode items = instance.path("value");
    for (int i = 0; i < items.size(); i++) {
      compare(prototype, items.get(i).path("value"), label, where + "[" + i + "]");
    }
  }

  /** The template element with the same semanticId, else the one with the same idShort. */
  private static Optional<JsonNode> match(JsonNode templateElements, JsonNode element) {
    Optional<String> sem = semanticId(element);
    if (sem.isPresent()) {
      for (JsonNode candidate : templateElements) {
        if (sem.equals(semanticId(candidate))) {
          return Optional.of(candidate);
        }
      }
    }
    Optional<String> idShort = text(element, "idShort");
    for (JsonNode candidate : templateElements) {
      if (idShort.isPresent() && idShort.equals(text(candidate, "idShort"))) {
        return Optional.of(candidate);
      }
    }
    return Optional.empty();
  }

  private static String qualify(String path, String idShort) {
    return path.isEmpty() ? idShort : path + "/" + idShort;
  }
}
