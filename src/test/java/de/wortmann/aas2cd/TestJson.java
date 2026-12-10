package de.wortmann.aas2cd;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** AAS JSON snippets for unit tests, written with single quotes for readability. */
final class TestJson {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  /** Not instantiable: static methods only. */
  private TestJson() {}

  /**
   * Parses JSON in which {@code '} stands for {@code "}.
   *
   * @param json the JSON text with single quotes
   * @return the parsed tree
   */
  static JsonNode json(String json) {
    try {
      return MAPPER.readTree(json.replace('\'', '"'));
    } catch (JsonProcessingException e) {
      throw new IllegalArgumentException("invalid test JSON: " + json, e);
    }
  }
}
