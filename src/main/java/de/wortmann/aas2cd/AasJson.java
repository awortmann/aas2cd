package de.wortmann.aas2cd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Read access to the JSON serialization of the AAS metamodel (IDTA-01001 V3.0). */
final class AasJson {

  /** Not instantiable: static methods only. */
  private AasJson() {}

  /**
   * Text of {@code field}, empty if the field is missing or null.
   *
   * @param node a JSON object, may be null
   * @param field field name
   * @return the text, or empty
   */
  static Optional<String> text(JsonNode node, String field) {
    JsonNode v = node == null ? null : node.get(field);
    return v == null || v.isNull() ? Optional.empty() : Optional.of(v.asText());
  }

  /**
   * The {@code modelType} of an element, {@code "?"} if missing.
   *
   * @param element an AAS element
   * @return the model type, e.g. {@code Property}
   */
  static String modelType(JsonNode element) {
    return text(element, "modelType").orElse("?");
  }

  /**
   * The (last key of the) semanticId of an element.
   *
   * @param element an AAS element
   * @return the semanticId, or empty
   */
  static Optional<String> semanticId(JsonNode element) {
    return lastKeyValue(element.path("semanticId"));
  }

  /**
   * Value of the last key of a reference, i.e. the referenced element or global id.
   *
   * @param reference an AAS reference
   * @return the value of its last key, or empty
   */
  static Optional<String> lastKeyValue(JsonNode reference) {
    JsonNode keys = reference.path("keys");
    if (keys.isArray() && keys.size() > 0) {
      return text(keys.get(keys.size() - 1), "value");
    }
    return Optional.empty();
  }

  /**
   * All key values of a reference joined by {@code /}, for messages and stereotypes.
   *
   * @param reference an AAS reference
   * @return e.g. {@code urn:sm/Drilling/MaxDepth}, or {@code (empty)}
   */
  static String describe(JsonNode reference) {
    List<String> parts = new ArrayList<>();
    for (JsonNode key : reference.path("keys")) {
      parts.add(text(key, "value").orElse("?"));
    }
    return parts.isEmpty() ? "(empty)" : String.join("/", parts);
  }

  /**
   * Text of a multi-language string list in the preferred language: English, else German,
   * else the first entry. Whitespace (including line breaks) is collapsed.
   *
   * @param langStrings array of {@code {language, text}} objects
   * @return the normalized text, or empty
   */
  static Optional<String> langString(JsonNode langStrings) {
    Map<String, String> texts = langStrings(langStrings);
    return preferredLanguage(texts).map(texts::get);
  }

  /**
   * All texts of a multi-language string list by language code (lower case), in input order;
   * whitespace is collapsed, blank texts are dropped, the first text of a language wins.
   *
   * @param langStrings array of {@code {language, text}} objects
   * @return the texts by language
   */
  static Map<String, String> langStrings(JsonNode langStrings) {
    Map<String, String> texts = new LinkedHashMap<>();
    for (JsonNode s : langStrings) {
      String language = text(s, "language").orElse("").toLowerCase(Locale.ROOT);
      normalizedText(s).ifPresent(t -> texts.putIfAbsent(language, t));
    }
    return texts;
  }

  /**
   * Specific asset ids as name to value, in input order; the first value of a name wins.
   *
   * @param specificAssetIds array of {@code {name, value}} objects
   * @return the values by name
   */
  static Map<String, String> specificAssetIds(JsonNode specificAssetIds) {
    Map<String, String> ids = new LinkedHashMap<>();
    for (JsonNode id : specificAssetIds) {
      text(id, "name").ifPresent(n -> ids.putIfAbsent(n, text(id, "value").orElse("")));
    }
    return ids;
  }

  /**
   * The preferred language among the keys: English, else German, else the first one. Regional
   * variants count ({@code en-US} is English).
   *
   * @param texts texts by language code
   * @return the preferred language code, empty if there is none
   */
  static Optional<String> preferredLanguage(Map<String, String> texts) {
    for (String preferred : List.of("en", "de")) {
      for (String language : texts.keySet()) {
        if (language.startsWith(preferred)) {
          return Optional.of(language);
        }
      }
    }
    return texts.keySet().stream().findFirst();
  }

  /** Text of a language string with collapsed whitespace, empty if blank. */
  private static Optional<String> normalizedText(JsonNode langString) {
    return text(langString, "text").map(t -> t.replaceAll("\\s+", " ").strip())
        .filter(t -> !t.isEmpty());
  }

  /**
   * Prototype element for an empty SubmodelElementList, built from its list attributes.
   *
   * @param list a SubmodelElementList
   * @return an element with the list's element type, value type and semanticId
   */
  static JsonNode syntheticListItem(JsonNode list) {
    ObjectNode node = JsonNodeFactory.instance.objectNode();
    node.put("modelType", text(list, "typeValueListElement").orElse("Property"));
    text(list, "valueTypeListElement").ifPresent(v -> node.put("valueType", v));
    if (list.has("semanticIdListElement")) {
      node.set("semanticId", list.get("semanticIdListElement"));
    }
    return node;
  }

  /**
   * Copy of a list item with the idShort of its list and without qualifiers.
   *
   * @param item a list item
   * @param idShort idShort of the list
   * @return the modified copy
   */
  static JsonNode withIdShort(JsonNode item, String idShort) {
    ObjectNode copy = item.deepCopy();
    copy.put("idShort", idShort);
    copy.remove("qualifiers");
    return copy;
  }
}
