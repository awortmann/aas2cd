package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.langString;
import static de.wortmann.aas2cd.AasJson.lastKeyValue;
import static de.wortmann.aas2cd.AasJson.semanticId;
import static de.wortmann.aas2cd.AasJson.text;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Index of the concept descriptions of the input environments and of the IEC 61360 data
 * specifications (DataSpecificationIec61360) they carry.
 *
 * <p>An element is described by the concept description its semanticId points to. A data
 * specification embedded in the element itself takes precedence over the one of the concept
 * description.
 */
final class ConceptDescriptions {

  /**
   * The IEC 61360 information relevant for a class diagram.
   *
   * @param idShort idShort of the concept description, used to name list element classes
   * @param definition definition in the preferred language (English, German, first)
   * @param unit unit symbol, e.g. {@code mm}
   * @param unitId identifier of the unit, e.g. an ECLASS IRDI
   * @param dataType IEC 61360 data type, e.g. {@code REAL_MEASURE}
   * @param valueFormat value format, e.g. {@code NR2..3.3}
   * @param valueList allowed values (empty if there is no value list)
   */
  record Concept(Optional<String> idShort, Optional<String> definition, Optional<String> unit,
      Optional<String> unitId, Optional<String> dataType, Optional<String> valueFormat,
      List<String> valueList) {

    static final Concept NONE = new Concept(Optional.empty(), Optional.empty(), Optional.empty(),
        Optional.empty(), Optional.empty(), Optional.empty(), List.of());

    /**
     * Fields of {@code override} replace those of this concept where present.
     *
     * @param override the concept with precedence
     * @return the combined concept
     */
    Concept overriddenBy(Concept override) {
      return new Concept(override.idShort.or(() -> idShort),
          override.definition.or(() -> definition), override.unit.or(() -> unit),
          override.unitId.or(() -> unitId), override.dataType.or(() -> dataType),
          override.valueFormat.or(() -> valueFormat),
          override.valueList.isEmpty() ? valueList : override.valueList);
    }
  }

  private final Map<String, Concept> byId = new HashMap<>();

  /** Creates an empty index; fill it with {@link #addAll}. */
  ConceptDescriptions() {}

  /**
   * Adds the concept descriptions of an environment; the first description of an id wins.
   *
   * @param environment an AAS environment
   */
  void addAll(JsonNode environment) {
    for (JsonNode cd : environment.path("conceptDescriptions")) {
      text(cd, "id").ifPresent(id -> byId.putIfAbsent(id,
          concept(text(cd, "idShort"), cd.path("embeddedDataSpecifications"))));
    }
  }

  /**
   * The concept of an element: its concept description, overridden by embedded data.
   *
   * @param element an AAS element
   * @return the concept, {@link Concept#NONE} if there is none
   */
  Concept of(JsonNode element) {
    Concept described = semanticId(element).map(byId::get).orElse(Concept.NONE);
    JsonNode embedded = element.path("embeddedDataSpecifications");
    return embedded.isEmpty() ? described
        : described.overriddenBy(concept(Optional.empty(), embedded));
  }

  /**
   * The idShort of the concept description with the given id.
   *
   * @param conceptId id of a concept description
   * @return its idShort, or empty
   */
  Optional<String> idShort(String conceptId) {
    return Optional.ofNullable(byId.get(conceptId)).flatMap(Concept::idShort);
  }

  /** Concept from the first DataSpecificationIec61360 among the data specifications. */
  private static Concept concept(Optional<String> idShort, JsonNode dataSpecifications) {
    for (JsonNode spec : dataSpecifications) {
      JsonNode content = spec.path("dataSpecificationContent");
      if ("DataSpecificationIec61360".equals(text(content, "modelType").orElse(""))) {
        List<String> values = new ArrayList<>();
        for (JsonNode pair : content.path("valueList").path("valueReferencePairs")) {
          text(pair, "value").map(String::strip).filter(v -> !v.isEmpty())
              .filter(v -> !values.contains(v)).ifPresent(values::add);
        }
        return new Concept(idShort, langString(content.path("definition")),
            nonBlank(content, "unit"), lastKeyValue(content.path("unitId")),
            nonBlank(content, "dataType"), nonBlank(content, "valueFormat"), values);
      }
    }
    return new Concept(idShort, Optional.empty(), Optional.empty(), Optional.empty(),
        Optional.empty(), Optional.empty(), List.of());
  }

  /** Stripped text of {@code field}, empty if missing or blank. */
  private static Optional<String> nonBlank(JsonNode node, String field) {
    return text(node, field).map(String::strip).filter(v -> !v.isEmpty());
  }
}
