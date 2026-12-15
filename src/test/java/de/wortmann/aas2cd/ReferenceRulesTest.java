package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertEquals;

import de.wortmann.aas2cd.InputFinding.Severity;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U24: unit tests of {@code ReferenceRules}: the constraints on the key chains of references
 * (AASd-121 to AASd-128) and on the external subject id of specific asset ids (AASd-133), each
 * with valid and invalid references, the order in which the rules for the first key apply, and
 * where references are found.
 */
@DisplayName("U24: ReferenceRules")
class ReferenceRulesTest {

  /** Findings for a JSON tree written with single quotes, as {@code rule pointer}. */
  private static List<String> findings(String tree) {
    List<String> out = new ArrayList<>();
    ReferenceRules.check(json(tree), (severity, rule, pointer, message) -> {
      assertEquals(Severity.ERROR, severity);
      out.add(rule + " " + pointer);
    });
    return out;
  }

  /** Findings for a single reference element with the given reference as value. */
  private static List<String> reference(String type, String... keys) {
    StringBuilder k = new StringBuilder();
    for (String key : keys) {
      String[] typeValue = key.split("=", 2);
      k.append(k.isEmpty() ? "" : ", ").append("{'type': '").append(typeValue[0])
          .append("', 'value': '").append(typeValue[1]).append("'}");
    }
    return findings("{'value': {'type': '" + type + "', 'keys': [" + k + "]}}");
  }

  private static final String MODEL = "ModelReference";
  private static final String EXTERNAL = "ExternalReference";

  /** Valid references of both kinds give no finding. */
  @DisplayName("gültige Referenzen")
  @Test
  void valid() {
    assertEquals(List.of(), reference(EXTERNAL, "GlobalReference=urn:x"));
    assertEquals(List.of(), reference(EXTERNAL, "GlobalReference=urn:x",
        "FragmentReference=page=3"));
    assertEquals(List.of(), reference(MODEL, "AssetAdministrationShell=urn:aas"));
    assertEquals(List.of(), reference(MODEL, "ConceptDescription=urn:cd"));
    assertEquals(List.of(), reference(MODEL, "Submodel=urn:sm",
        "SubmodelElementCollection=C", "Property=P"));
    assertEquals(List.of(), reference(MODEL, "Submodel=urn:sm", "SubmodelElementList=L",
        "Property=12"));
    assertEquals(List.of(), reference(MODEL, "Submodel=urn:sm", "SubmodelElementList=L",
        "Property=+3"));
    assertEquals(List.of(), reference(MODEL, "Submodel=urn:sm", "File=F",
        "FragmentReference=#p"));
    assertEquals(List.of(), reference(MODEL, "Submodel=urn:sm", "Blob=B",
        "FragmentReference=#p"));
  }

  /**
   * AASd-121 for a first key that is no globally identifiable; then AASd-122 and AASd-123 are
   * not reported in addition. An external reference that starts like this also ends wrongly
   * (AASd-124).
   */
  @DisplayName("AASd-121 vor AASd-122 und AASd-123")
  @Test
  void firstKey() {
    assertEquals(List.of("AASd-121 /value/keys/0/type"),
        reference(MODEL, "Property=P"));
    assertEquals(List.of("AASd-121 /value/keys/0/type", "AASd-124 /value/keys/0/type"),
        reference(EXTERNAL, "Property=P"));
  }

  /** AASd-122: an external reference starts with GlobalReference. */
  @DisplayName("AASd-122: Anfang externer Referenzen")
  @Test
  void externalStart() {
    assertEquals(List.of("AASd-122 /value/keys/0/type"),
        reference(EXTERNAL, "Submodel=urn:sm", "GlobalReference=urn:x"));
  }

  /** AASd-123: a model reference starts with an identifiable of the AAS. */
  @DisplayName("AASd-123: Anfang von Modellreferenzen")
  @Test
  void modelStart() {
    assertEquals(List.of("AASd-123 /value/keys/0/type"),
        reference(MODEL, "GlobalReference=urn:x"));
  }

  /** AASd-124: an external reference ends with GlobalReference or FragmentReference. */
  @DisplayName("AASd-124: Ende externer Referenzen")
  @Test
  void externalEnd() {
    assertEquals(List.of("AASd-124 /value/keys/1/type"),
        reference(EXTERNAL, "GlobalReference=urn:x", "Submodel=urn:sm"));
  }

  /** AASd-125: the keys after the first key of a model reference are fragment keys. */
  @DisplayName("AASd-125: Schlüssel nach dem ersten")
  @Test
  void fragmentKeys() {
    assertEquals(List.of("AASd-125 /value/keys/1/type", "AASd-125 /value/keys/2/type"),
        reference(MODEL, "Submodel=urn:sm", "Submodel=urn:other", "GlobalReference=urn:x"));
  }

  /** AASd-126 and AASd-127: where a FragmentReference may stand in a model reference. */
  @DisplayName("AASd-126 und AASd-127: FragmentReference")
  @Test
  void fragmentReference() {
    assertEquals(List.of("AASd-126 /value/keys/2/type"),
        reference(MODEL, "Submodel=urn:sm", "File=F", "FragmentReference=#a", "Property=P"));
    assertEquals(List.of("AASd-127 /value/keys/2/type"),
        reference(MODEL, "Submodel=urn:sm", "Property=P", "FragmentReference=#a"));
  }

  /** AASd-128: the key after a SubmodelElementList is a non-negative integer. */
  @DisplayName("AASd-128: Index nach einer Liste")
  @Test
  void listIndex() {
    assertEquals(List.of("AASd-128 /value/keys/2/value"),
        reference(MODEL, "Submodel=urn:sm", "SubmodelElementList=L", "Property=P"));
    assertEquals(List.of("AASd-128 /value/keys/2/value"),
        reference(MODEL, "Submodel=urn:sm", "SubmodelElementList=L", "Property=-1"));
    // a list as last key needs no index
    assertEquals(List.of(), reference(MODEL, "Submodel=urn:sm", "SubmodelElementList=L"));
  }

  /** Keys with an unknown type are left to the schema; empty keys, too. */
  @DisplayName("unbekannte Schlüsseltypen und leere Schlüssel")
  @Test
  void leftToSchema() {
    assertEquals(List.of(), reference(MODEL, "Sumbodel=urn:sm", "Property=P"));
    assertEquals(List.of(), findings("{'value': {'type': 'ModelReference', 'keys': []}}"));
    String environment = "{'submodels': [{'modelType': 'Submodel', 'id': 'urn:sm', "
        + "'semanticId': {'type': 'ExternalReference', 'keys': []}}]}";
    List<InputFinding> f = InputChecker.check("in.json",
        environment.replace('\'', '"').getBytes(StandardCharsets.UTF_8), json(environment));
    assertEquals(1, f.size(), f::toString);
    assertEquals("schema", f.get(0).rule());
    assertEquals(Severity.ERROR, f.get(0).severity());
    assertEquals("reference without keys; the metamodel requires at least one key",
        f.get(0).message());
  }

  /**
   * References are found anywhere in the tree, also nested ones such as a
   * {@code referredSemanticId}; AASd-133 applies to the specific asset ids of shells and
   * entities.
   */
  @DisplayName("Fundorte und AASd-133")
  @Test
  void locations() {
    assertEquals(List.of("AASd-123 /submodels/0/semanticId/referredSemanticId/keys/0/type"),
        findings("{'submodels': [{'semanticId': {'type': 'ModelReference', 'keys': ["
            + "{'type': 'Submodel', 'value': 'urn:sm'}], 'referredSemanticId': {'type': "
            + "'ModelReference', 'keys': [{'type': 'GlobalReference', 'value': 'urn:x'}]}}}]}"));
    assertEquals(List.of(
            "AASd-133 /assetAdministrationShells/0/assetInformation/specificAssetIds/1/"
                + "externalSubjectId/type",
            "AASd-133 /submodels/0/submodelElements/0/specificAssetIds/0/externalSubjectId/type"),
        findings("{'assetAdministrationShells': [{'assetInformation': {'specificAssetIds': ["
            + "{'name': 'a', 'value': '1', 'externalSubjectId': {'type': 'ExternalReference', "
            + "'keys': [{'type': 'GlobalReference', 'value': 'urn:x'}]}}, "
            + "{'name': 'b', 'value': '2', 'externalSubjectId': {'type': 'ModelReference', "
            + "'keys': [{'type': 'Submodel', 'value': 'urn:sm'}]}}]}}], "
            + "'submodels': [{'submodelElements': [{'modelType': 'Entity', 'specificAssetIds': "
            + "[{'name': 'c', 'value': '3', 'externalSubjectId': {'type': 'ModelReference', "
            + "'keys': [{'type': 'AssetAdministrationShell', 'value': 'urn:aas'}]}}]}]}]}"));
  }
}
