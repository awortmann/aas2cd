package de.wortmann.aas2cd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Checks an environment against the JSON schema of the AAS metamodel (IDTA-01001-3-1), which
 * AAS4J ships as {@code aas.json}.
 *
 * <p>The schema chooses the type of a submodel element with {@code oneOf} over all element
 * types. A single wrong property then fails every alternative, and a validator reports the
 * failures of all of them. Before use, each {@code *_choice} definition is rewritten to check
 * {@code modelType} against the list of types and the element only against the definition its
 * {@code modelType} names ({@code if}/{@code then}), so that each mistake is reported once.
 */
final class InputSchema {

  /**
   * A schema violation.
   *
   * @param pointer JSON pointer of the offending node
   * @param keyword the schema keyword that failed, e.g. {@code enum} or {@code required}
   * @param message the validator's message, in English
   */
  record Violation(String pointer, String keyword, String message) {}

  private static final ObjectMapper JSON = new ObjectMapper();

  /** The schema, loaded on first use. */
  private static final class Holder {
    static final Schema SCHEMA = load();
  }

  /** Not instantiable: static methods only. */
  private InputSchema() {}

  /**
   * Validates an environment.
   *
   * @param environment the environment as aas2cd reads it
   * @return the violations, in document order of the validator
   */
  static List<Violation> validate(JsonNode environment) {
    String text;
    try {
      text = JSON.writeValueAsString(environment);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    List<Violation> violations = new ArrayList<>();
    for (Error e : Holder.SCHEMA.validate(text, InputFormat.JSON)) {
      violations.add(new Violation(e.getInstanceLocation().toString(), e.getKeyword(),
          e.getMessage()));
    }
    return violations;
  }

  /** Loads {@code aas.json} from the class path and rewrites its type choices. */
  private static Schema load() {
    try (InputStream in = InputSchema.class.getResourceAsStream("/aas.json")) {
      if (in == null) {
        throw new IllegalStateException("AAS JSON schema aas.json not on the class path");
      }
      ObjectNode schema = (ObjectNode) JSON.readTree(in);
      ObjectNode definitions = (ObjectNode) schema.get("definitions");
      List<String> choices = new ArrayList<>();
      definitions.fieldNames().forEachRemaining(n -> {
        if (n.endsWith("_choice") && definitions.get(n).has("oneOf")) {
          choices.add(n);
        }
      });
      choices.forEach(n -> definitions.set(n, byModelType((ArrayNode) definitions.get(n)
          .get("oneOf"))));
      SchemaRegistry registry = SchemaRegistry.withDefaultDialect(
          SpecificationVersion.DRAFT_2019_09, b -> b.schemaRegistryConfig(
              SchemaRegistryConfig.builder().locale(Locale.ENGLISH).build()));
      return registry.getSchema(JSON.writeValueAsString(schema), InputFormat.JSON);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * A choice between types as one check of {@code modelType} and one conditional reference per
   * type: {@code if modelType = T then $ref T}.
   *
   * @param alternatives the {@code oneOf} array of {@code $ref}s
   * @return the replacement definition
   */
  static ObjectNode byModelType(ArrayNode alternatives) {
    ObjectNode choice = JSON.createObjectNode();
    choice.putArray("required").add("modelType");
    ArrayNode types = choice.putObject("properties").putObject("modelType").putArray("enum");
    ArrayNode branches = choice.putArray("allOf");
    for (JsonNode alternative : alternatives) {
      String ref = alternative.path("$ref").asText();
      String type = ref.substring(ref.lastIndexOf('/') + 1);
      types.add(type);
      ObjectNode branch = branches.addObject();
      ObjectNode condition = branch.putObject("if");
      condition.putObject("properties").putObject("modelType").put("const", type);
      condition.putArray("required").add("modelType");
      branch.putObject("then").put("$ref", ref);
    }
    return choice;
  }
}
