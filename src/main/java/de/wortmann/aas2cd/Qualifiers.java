package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.text;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.Stereotype;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Interpretation of the qualifiers of IDTA submodel templates (IDTA-01001, SMT specification).
 *
 * <ul>
 *   <li>{@code SMT/Cardinality} (and the legacy types {@code Cardinality}, {@code Multiplicity})
 *       give the multiplicity,</li>
 *   <li>{@code FormChoices} gives the allowed values of a property, which becomes an enum,</li>
 *   <li>the constraint and default qualifiers listed in {@link #STEREOTYPE_NAMES} become
 *       stereotypes,</li>
 *   <li>all other qualifiers, in particular editor hints ({@code FormInfo}, {@code EditIdShort})
 *       and examples ({@code SMT/ExampleValue}), are ignored: they describe how to fill a
 *       template, not the type.</li>
 * </ul>
 */
final class Qualifiers {

  /** Qualifier types that denote the multiplicity of an element. */
  private static final Set<String> CARDINALITY_TYPES = Set.of(
      "SMT/Cardinality", "Cardinality", "Multiplicity", "SMT/SMT/Cardinality");

  /** Qualifier types that become stereotypes, with the stereotype name. */
  private static final Map<String, String> STEREOTYPE_NAMES = Map.of(
      "SMT/AllowedValue", "allowedValue",
      "SMT/AllowedRange", "allowedRange",
      "SMT/RequiredLang", "requiredLang",
      "SMT/DefaultValue", "defaultValue",
      "SMT/InitialValue", "initialValue",
      "SMT/EitherOr", "eitherOr",
      "SMT/AccessMode", "accessMode");

  /** Qualifier types that list the allowed values of a property, separated by {@code ;}. */
  private static final Set<String> FORM_CHOICE_TYPES = Set.of("FormChoices", "SMT/FormChoices");

  /** Not instantiable: static methods only. */
  private Qualifiers() {}

  /**
   * Multiplicity from the cardinality qualifier, {@code fallback} if there is none.
   *
   * @param element an AAS element
   * @param fallback multiplicity without qualifier
   * @return the multiplicity
   */
  static Card cardinality(JsonNode element, Card fallback) {
    for (JsonNode q : element.path("qualifiers")) {
      if (CARDINALITY_TYPES.contains(text(q, "type").orElse(""))) {
        return switch (text(q, "value").orElse("")) {
          case "One" -> Card.ONE;
          case "ZeroToOne" -> Card.OPTIONAL;
          case "ZeroToMany" -> Card.MANY;
          case "OneToMany" -> Card.SOME;
          default -> fallback;
        };
      }
    }
    return fallback;
  }

  /**
   * Allowed values from a {@code FormChoices} qualifier, e.g. {@code Full;OneDown;OneUp}.
   *
   * @param element an AAS element
   * @return the distinct values, or empty
   */
  static Optional<List<String>> formChoices(JsonNode element) {
    for (JsonNode q : element.path("qualifiers")) {
      if (FORM_CHOICE_TYPES.contains(text(q, "type").orElse(""))) {
        List<String> values = Arrays.stream(text(q, "value").orElse("").split(";"))
            .map(String::strip).filter(v -> !v.isEmpty()).distinct().toList();
        if (!values.isEmpty()) {
          return Optional.of(values);
        }
      }
    }
    return Optional.empty();
  }

  /**
   * Stereotypes for the constraint and default qualifiers of an element. Several qualifiers of
   * the same type (e.g. one {@code SMT/RequiredLang} per language) are joined by {@code ", "}.
   *
   * @param element an AAS element
   * @return the stereotypes in qualifier order
   */
  static List<Stereotype> stereotypes(JsonNode element) {
    Map<String, List<String>> values = new LinkedHashMap<>();
    for (JsonNode q : element.path("qualifiers")) {
      String name = STEREOTYPE_NAMES.get(text(q, "type").orElse(""));
      if (name != null) {
        List<String> list = values.computeIfAbsent(name, k -> new ArrayList<>());
        text(q, "value").filter(v -> !v.isBlank()).ifPresent(list::add);
      }
    }
    List<Stereotype> result = new ArrayList<>();
    values.forEach((name, list) -> result.add(list.isEmpty()
        ? Stereotype.of(name) : Stereotype.of(name, String.join(", ", list))));
    return result;
  }
}
