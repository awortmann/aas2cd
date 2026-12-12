package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U20: unit tests of {@link MetamodelVersion}, which recognizes input for the metamodel V1.0 or
 * V2.0 by features that V3.0 and V3.1 do not have.
 */
@DisplayName("U20: MetamodelVersion")
class MetamodelVersionTest {

  private static byte[] bytes(String s) {
    return s.getBytes(StandardCharsets.UTF_8);
  }

  /** Each JSON feature of V2.0 on its own is recognized, with the first one found. */
  @DisplayName("erkennt Merkmale von V2.0 in JSON")
  @Test
  void jsonFeatures() {
    assertEquals(Optional.of("assets"), MetamodelVersion.oldJsonFeature(
        json("{'assets': [], 'submodels': []}")));
    assertEquals(Optional.of("submodels: identification"), MetamodelVersion.oldJsonFeature(
        json("{'submodels': [{'identification': {'id': 'urn:x'}}]}")));
    assertEquals(Optional.of("conceptDescriptions: modelType object"),
        MetamodelVersion.oldJsonFeature(json("{'conceptDescriptions': [{'id': 'urn:cd', "
            + "'modelType': {'name': 'ConceptDescription'}}]}")));
  }

  /** V3 environments, also empty ones and ones with a property named like a V2 feature. */
  @DisplayName("lässt V3-JSON durch")
  @Test
  void jsonV3() {
    assertEquals(Optional.empty(), MetamodelVersion.oldJsonFeature(json("{}")));
    assertEquals(Optional.empty(), MetamodelVersion.oldJsonFeature(json(
        "{'submodels': [{'id': 'urn:sm', 'modelType': 'Submodel', 'submodelElements': "
        + "[{'idShort': 'assets', 'modelType': 'Property', 'value': 'identification'}]}]}")));
    assertDoesNotThrow(() -> MetamodelVersion.checkJson("v3.json",
        json("{'assetAdministrationShells': [{'id': 'urn:aas', "
            + "'modelType': 'AssetAdministrationShell'}]}")));
  }

  /** XML: the namespaces of V1.0 and V2.0 are rejected, those of V3.0 and V3.1 are not. */
  @DisplayName("erkennt den XML-Namespace")
  @Test
  void xmlNamespaces() {
    MetamodelVersion.UnsupportedVersionException e = assertThrows(
        MetamodelVersion.UnsupportedVersionException.class,
        () -> MetamodelVersion.checkXml("old.xml",
            bytes("<aas:aasenv xmlns:aas=\"http://www.admin-shell.io/aas/2/0\"/>")));
    assertEquals("old.xml: metamodel V2.0 is not supported; aas2cd reads V3.0 and V3.1 "
        + "(convert the file, e.g. with the AASX Package Explorer)", e.getMessage());
    assertThrows(MetamodelVersion.UnsupportedVersionException.class,
        () -> MetamodelVersion.checkXml("old.xml",
            bytes("<aasenv xmlns=\"http://www.admin-shell.io/aas/1/0\"/>")));
    for (String ns : new String[] {"3/0", "3/1"}) {
      assertDoesNotThrow(() -> MetamodelVersion.checkXml("new.xml",
          bytes("<environment xmlns=\"https://admin-shell.io/aas/" + ns + "\"/>")));
    }
  }

  /** Only the head of the document is searched: the namespace is declared at the root. */
  @DisplayName("sucht nur am Anfang des XML-Dokuments")
  @Test
  void xmlHeadOnly() {
    String late = "<environment xmlns=\"https://admin-shell.io/aas/3/0\">" + " ".repeat(5000)
        + "<value>see http://www.admin-shell.io/aas/2/0</value></environment>";
    assertDoesNotThrow(() -> MetamodelVersion.checkXml("v3.xml", bytes(late)));
  }
}
