package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.text;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.InputFinding.Severity;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Checks the constraints of the metamodel on references (IDTA-01001-3-1, class
 * {@code Reference}, AASd-121 to AASd-128) and on the external subject id of specific asset
 * ids (AASd-133). The {@link InputChecker} runs these rules after the JSON schema.
 *
 * <p>A reference is any JSON object with a {@code type} and an array {@code keys}: semantic
 * ids, values of reference elements, ends of relationships, the submodels of a shell,
 * {@code derivedFrom}, {@code isCaseOf}, {@code referredSemanticId} and so on. The rules
 * follow the formal invariants of aas-core-meta ({@code v3_1.py}), which state the constraints
 * of the specification as code:
 *
 * <ul>
 *   <li>AASd-121: the first key is a globally identifiable;</li>
 *   <li>AASd-122 / AASd-123: an external reference starts with {@code GlobalReference}, a
 *       model reference with an identifiable of the AAS;</li>
 *   <li>AASd-124: an external reference ends with {@code GlobalReference} or
 *       {@code FragmentReference};</li>
 *   <li>AASd-125: in a model reference, the keys after the first are fragment keys (submodel
 *       elements or {@code FragmentReference});</li>
 *   <li>AASd-126: only the last key of a model reference may be a {@code FragmentReference};
 *       </li>
 *   <li>AASd-127: a {@code FragmentReference} follows a {@code File} or {@code Blob};</li>
 *   <li>AASd-128: the key after a {@code SubmodelElementList} is the index of the item, a
 *       non-negative integer.</li>
 * </ul>
 *
 * <p>Each reference yields at most one finding for its first key: AASd-121 implies the
 * weaker AASd-122 and AASd-123, so these are checked only if AASd-121 holds. Keys whose type
 * is no valid key type are left to the schema, which reports them already.
 */
final class ReferenceRules {

  /** Receives a finding; implemented by the {@link InputChecker}. */
  @FunctionalInterface
  interface Sink {
    /**
     * Receives one finding.
     *
     * @param severity error or warning
     * @param rule the constraint, e.g. {@code AASd-128}
     * @param pointer JSON pointer to the offending property
     * @param message what is wrong and what the constraint requires
     */
    void add(Severity severity, String rule, String pointer, String message);
  }

  private static final String GLOBAL = "GlobalReference";
  private static final String FRAGMENT = "FragmentReference";
  private static final String LIST = "SubmodelElementList";

  /** Identifiables of the AAS ({@code AAS_identifiables}). */
  private static final Set<String> AAS_IDENTIFIABLES =
      Set.of("AssetAdministrationShell", "ConceptDescription", "Identifiable", "Submodel");

  /** Submodel elements as key types ({@code AAS_submodel_elements_as_keys}). */
  private static final Set<String> SUBMODEL_ELEMENTS = Set.of("AnnotatedRelationshipElement",
      "BasicEventElement", "Blob", "Capability", "DataElement", "Entity", "EventElement", "File",
      "MultiLanguageProperty", "Operation", "Property", "Range", "ReferenceElement",
      "RelationshipElement", "SubmodelElement", "SubmodelElementCollection", LIST);

  /** All values of {@code KeyTypes}. */
  private static final Set<String> KEY_TYPES = union(AAS_IDENTIFIABLES, SUBMODEL_ELEMENTS,
      Set.of(GLOBAL, FRAGMENT, "Referable"));

  /** A non-negative integer as in {@code xs:nonNegativeInteger}. */
  private static final Pattern INDEX = Pattern.compile("-0|\\+?[0-9]+");

  private final Sink sink;

  private ReferenceRules(Sink sink) {
    this.sink = sink;
  }

  /**
   * Checks all references and specific asset ids of an environment.
   *
   * @param environment the environment as JSON tree
   * @param sink receives the findings, with JSON pointers into the environment
   */
  static void check(JsonNode environment, Sink sink) {
    new ReferenceRules(sink).walk(environment, "");
  }

  /** Visits every node of the tree: references, and specific asset ids in their lists. */
  private void walk(JsonNode node, String pointer) {
    if (node.isObject()) {
      if (node.path("keys").isArray() && node.path("type").isTextual()) {
        reference(node, pointer);
      }
      for (Iterator<Map.Entry<String, JsonNode>> it = node.fields(); it.hasNext();) {
        Map.Entry<String, JsonNode> field = it.next();
        String child = pointer + "/" + escape(field.getKey());
        if ("specificAssetIds".equals(field.getKey())) {
          specificAssetIds(field.getValue(), child);
        }
        walk(field.getValue(), child);
      }
    } else if (node.isArray()) {
      for (int i = 0; i < node.size(); i++) {
        walk(node.get(i), pointer + "/" + i);
      }
    }
  }

  /** AASd-133: the external subject id of a specific asset id is an external reference. */
  private void specificAssetIds(JsonNode ids, String pointer) {
    for (int i = 0; i < ids.size(); i++) {
      String at = pointer + "/" + i + "/externalSubjectId/type";
      text(ids.get(i).path("externalSubjectId"), "type")
          .filter(t -> !"ExternalReference".equals(t))
          .ifPresent(t -> sink.add(Severity.ERROR, "AASd-133", at, "externalSubjectId is a " + t
              + "; it must be an ExternalReference"));
    }
  }

  /** The rules for one reference; at most one finding per rule. */
  private void reference(JsonNode reference, String pointer) {
    String type = reference.path("type").asText();
    JsonNode keys = reference.path("keys");
    if (keys.isEmpty() || !allKnown(keys)) {
      return;
    }
    boolean model = "ModelReference".equals(type);
    boolean external = "ExternalReference".equals(type);
    firstKey(keyType(keys, 0), model, external, pointer + "/keys/0/type");
    String last = keyType(keys, keys.size() - 1);
    if (external && !GLOBAL.equals(last) && !FRAGMENT.equals(last)) {
      error("AASd-124", pointer, keys.size() - 1, "external reference ends with a key of type "
          + last + "; it must end with " + GLOBAL + " or " + FRAGMENT);
    }
    if (model) {
      modelKeys(keys, pointer);
    }
  }

  /** AASd-121, and AASd-122 or AASd-123 if AASd-121 holds. */
  private void firstKey(String first, boolean model, boolean external, String at) {
    if (!GLOBAL.equals(first) && !AAS_IDENTIFIABLES.contains(first)) {
      sink.add(Severity.ERROR, "AASd-121", at, "reference starts with a key of type " + first
          + "; it must start with " + GLOBAL + " or an identifiable (AssetAdministrationShell, "
          + "Submodel, ConceptDescription, Identifiable)");
    } else if (external && !GLOBAL.equals(first)) {
      sink.add(Severity.ERROR, "AASd-122", at, "external reference starts with a key of type "
          + first + "; it must start with " + GLOBAL);
    } else if (model && !AAS_IDENTIFIABLES.contains(first)) {
      sink.add(Severity.ERROR, "AASd-123", at, "model reference starts with a key of type "
          + first + "; it must start with AssetAdministrationShell, Submodel, "
          + "ConceptDescription or Identifiable");
    }
  }

  /** AASd-125 to AASd-128 for the keys after the first key of a model reference. */
  private void modelKeys(JsonNode keys, String pointer) {
    for (int i = 1; i < keys.size(); i++) {
      String type = keyType(keys, i);
      String previous = keyType(keys, i - 1);
      if (!FRAGMENT.equals(type) && !SUBMODEL_ELEMENTS.contains(type)) {
        error("AASd-125", pointer, i, "key " + (i + 1) + " of the model reference has type "
            + type + "; the keys after the first must denote submodel elements or a "
            + FRAGMENT);
      } else if (FRAGMENT.equals(type) && i < keys.size() - 1) {
        error("AASd-126", pointer, i, FRAGMENT + " is key " + (i + 1) + " of " + keys.size()
            + "; only the last key of a model reference may be a " + FRAGMENT);
      } else if (FRAGMENT.equals(type) && !"File".equals(previous) && !"Blob".equals(previous)) {
        error("AASd-127", pointer, i, FRAGMENT + " follows a key of type " + previous
            + "; it may only follow File or Blob");
      }
      String value = keys.get(i).path("value").asText();
      if (LIST.equals(previous) && !INDEX.matcher(value).matches()) {
        sink.add(Severity.ERROR, "AASd-128", pointer + "/keys/" + i + "/value", "key "
            + (i + 1) + " follows a " + LIST + " and has the value \"" + value
            + "\"; it must be the index of the list item (a non-negative integer)");
      }
    }
  }

  private void error(String rule, String pointer, int key, String message) {
    sink.add(Severity.ERROR, rule, pointer + "/keys/" + key + "/type", message);
  }

  private static String keyType(JsonNode keys, int i) {
    return keys.get(i).path("type").asText();
  }

  private static boolean allKnown(JsonNode keys) {
    for (JsonNode key : keys) {
      if (!KEY_TYPES.contains(key.path("type").asText())) {
        return false;
      }
    }
    return true;
  }

  @SafeVarargs
  private static Set<String> union(Set<String>... sets) {
    return Arrays.stream(sets).flatMap(Set::stream).collect(Collectors.toUnmodifiableSet());
  }

  private static String escape(String name) {
    return name.replace("~", "~0").replace("/", "~1");
  }
}
