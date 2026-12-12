package de.wortmann.aas2cd;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U19: unit tests of {@link XmlDefaults}, which writes the metamodel default
 * {@code orderRelevant = true} into submodel element lists before AAS4J reads an XML document.
 */
@DisplayName("U19: XmlDefaults")
class XmlDefaultsTest {

  private static final String NS = "https://admin-shell.io/aas/3/1";

  private static byte[] bytes(String xml) {
    return xml.getBytes(StandardCharsets.UTF_8);
  }

  private static String completed(String xml) throws IOException {
    return new String(XmlDefaults.withOrderRelevant(new ByteArrayInputStream(bytes(xml)))
        .readAllBytes(), StandardCharsets.UTF_8);
  }

  private static String list(String id, String children) {
    return "<submodelElementList><idShort>" + id + "</idShort>" + children
        + "</submodelElementList>";
  }

  private static String environment(String elements) {
    return "<environment xmlns=\"" + NS + "\"><submodels><submodel><idShort>S</idShort>"
        + "<submodelElements>" + elements + "</submodelElements></submodel></submodels>"
        + "</environment>";
  }

  /** A list without orderRelevant gets it, in the position the XML schema prescribes. */
  @DisplayName("ergänzt orderRelevant vor typeValueListElement")
  @Test
  void insertsBeforeTypeValueListElement() throws IOException {
    String xml = completed(environment(list("Axes",
        "<typeValueListElement>Property</typeValueListElement>")));
    assertTrue(xml.contains("<idShort>Axes</idShort><orderRelevant>true</orderRelevant>"
        + "<typeValueListElement>"), xml);
  }

  /** An explicit value is kept, and a list that has one gets no second. */
  @DisplayName("behält einen angegebenen Wert")
  @Test
  void keepsExplicitValue() throws IOException {
    String xml = completed(environment(list("Tools",
        "<orderRelevant>false</orderRelevant><typeValueListElement>Property"
        + "</typeValueListElement>") + list("Axes", "<typeValueListElement>Property"
        + "</typeValueListElement>")));
    assertTrue(xml.contains("<orderRelevant>false</orderRelevant>"), xml);
    assertEquals(2, xml.split("<orderRelevant>", -1).length - 1, xml);
  }

  /** Nested lists and lists without later children; a namespace prefix is reused. */
  @DisplayName("verschachtelte Listen und Namensraum-Präfix")
  @Test
  void nestedListsAndPrefix() throws IOException {
    String xml = completed("<aas:environment xmlns:aas=\"" + NS + "\"><aas:submodels>"
        + "<aas:submodel><aas:submodelElements><aas:submodelElementList>"
        + "<aas:idShort>Outer</aas:idShort><aas:value><aas:submodelElementList>"
        + "<aas:idShort>Inner</aas:idShort></aas:submodelElementList></aas:value>"
        + "</aas:submodelElementList></aas:submodelElements></aas:submodel>"
        + "</aas:submodels></aas:environment>");
    assertTrue(xml.contains("<aas:idShort>Outer</aas:idShort><aas:orderRelevant>true"
        + "</aas:orderRelevant><aas:value>"), xml);
    assertTrue(xml.contains("<aas:idShort>Inner</aas:idShort><aas:orderRelevant>true"
        + "</aas:orderRelevant></aas:submodelElementList>"), xml);
  }

  /** Without lists that lack the element, and for malformed XML, the bytes stay unchanged. */
  @DisplayName("lässt Dokumente ohne Änderungsbedarf und fehlerhaftes XML unverändert")
  @Test
  void unchangedOtherwise() throws IOException {
    String noLists = environment("<property><idShort>P</idShort></property>");
    String broken = environment(list("Axes", "")).substring(0, 80);
    for (String xml : new String[] {noLists, broken}) {
      assertArrayEquals(bytes(xml),
          XmlDefaults.withOrderRelevant(new ByteArrayInputStream(bytes(xml))).readAllBytes());
    }
  }

  /** A document type declaration is not processed (no external entities). */
  @DisplayName("verarbeitet keine DTD")
  @Test
  void rejectsDoctype() throws IOException {
    String xml = "<!DOCTYPE environment [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>"
        + environment(list("Axes", "<value>&e;</value>"));
    String result = completed(xml);
    assertEquals(xml, result);
    assertFalse(result.contains("root:"), result);
  }
}
