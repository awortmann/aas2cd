package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.modelType;
import static de.wortmann.aas2cd.AasJson.text;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Which AAS elements carry instance values, i.e. contribute to the object diagram. Submodels
 * with {@code kind = Template} never do, also not with example values. A value is a non-empty
 * Property, File, Blob or MultiLanguageProperty, a Range bound, an event (its state), or an
 * operation variable with a value, also inside collections, entities and lists.
 */
final class InstanceValues {

  /** Not instantiable: static methods only. */
  private InstanceValues() {
  }

  /**
   * Whether a submodel is an instance with at least one value.
   *
   * @param submodel a submodel
   * @return true if it contributes to the object diagram
   */
  static boolean isInstanceWithValues(JsonNode submodel) {
    return !"Template".equals(text(submodel, "kind").orElse("Instance"))
        && anyValue(submodel.path("submodelElements"));
  }

  /**
   * Whether any of the elements (recursively) carries a value.
   *
   * @param elements submodel elements
   * @return true if one of them, or of their children, has a value
   */
  static boolean anyValue(JsonNode elements) {
    for (JsonNode e : elements) {
      JsonNode value = e.path("value");
      boolean data = switch (modelType(e)) {
        case "Property", "File", "Blob", "MultiLanguageProperty", "Range" -> !lacksValue(e);
        case "BasicEventElement" -> true;
        case "Operation" -> !OperationValues.call(e).isEmpty();
        default -> false;
      };
      if (data || anyValue(value.isArray() ? value : e.path("statements"))) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether an element that can carry a value has none. A Property, File or Blob has no value
   * if {@code value} is missing, null or the empty string; a MultiLanguageProperty if
   * {@code value} is missing or an empty list; a Range if both {@code min} and {@code max} are
   * missing; a ReferenceElement if {@code value} is missing. Other elements are never without a
   * value: the content of collections, lists and entities is structure, not a value.
   *
   * @param e a submodel element
   * @return true if the element could carry a value but has none
   */
  static boolean lacksValue(JsonNode e) {
    JsonNode value = e.path("value");
    return switch (modelType(e)) {
      case "Property", "File", "Blob" -> value.asText("").isEmpty();
      case "MultiLanguageProperty" -> value.isEmpty();
      case "Range" -> !e.hasNonNull("min") && !e.hasNonNull("max");
      case "ReferenceElement" -> value.isMissingNode() || value.isNull();
      default -> false;
    };
  }
}
