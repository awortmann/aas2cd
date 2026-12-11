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
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
   * @param preferredName preferred name in the preferred language
   * @param shortName short name in the preferred language
   * @param symbol formula symbol, e.g. {@code d_max}
   * @param levelType the levels a value is given for, e.g. {@code min,max}
   */
  record Concept(Optional<String> idShort, Optional<String> definition, Optional<String> unit,
      Optional<String> unitId, Optional<String> dataType, Optional<String> valueFormat,
      List<String> valueList, Optional<String> preferredName, Optional<String> shortName,
      Optional<String> symbol, Optional<String> levelType) {

    static final Concept NONE = withIdShort(Optional.empty());

    /**
     * A concept without IEC 61360 information.
     *
     * @param idShort idShort of the concept description
     * @return the concept
     */
    static Concept withIdShort(Optional<String> idShort) {
      return new Concept(idShort, Optional.empty(), Optional.empty(), Optional.empty(),
          Optional.empty(), Optional.empty(), List.of(), Optional.empty(), Optional.empty(),
          Optional.empty(), Optional.empty());
    }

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
          override.valueList.isEmpty() ? valueList : override.valueList,
          override.preferredName.or(() -> preferredName), override.shortName.or(() -> shortName),
          override.symbol.or(() -> symbol), override.levelType.or(() -> levelType));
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
            nonBlank(content, "dataType"), nonBlank(content, "valueFormat"), values,
            langString(content.path("preferredName")), langString(content.path("shortName")),
            nonBlank(content, "symbol"), levelType(content.path("levelType")));
      }
    }
    return Concept.withIdShort(idShort);
  }

  /**
   * The levels set in an IEC 61360 {@code levelType}, in the order min, nom, typ, max, joined by
   * commas; empty if none is set.
   */
  private static Optional<String> levelType(JsonNode levelType) {
    String levels = Stream.of("min", "nom", "typ", "max")
        .filter(l -> levelType.path(l).asBoolean(false))
        .collect(Collectors.joining(","));
    return levels.isEmpty() ? Optional.empty() : Optional.of(levels);
  }

  /** Stripped text of {@code field}, empty if missing or blank. */
  private static Optional<String> nonBlank(JsonNode node, String field) {
    return text(node, field).map(String::strip).filter(v -> !v.isEmpty());
  }
}
