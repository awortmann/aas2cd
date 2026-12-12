package de.wortmann.aas2cd;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Restores metamodel defaults in an AAS XML document before AAS4J reads it.
 *
 * <p>The metamodel (V3.0 and V3.1) makes {@code orderRelevant} of a
 * {@code SubmodelElementList} optional with default {@code true}. AAS4J 3 stores the attribute as
 * a primitive {@code boolean} that starts as {@code false} and builds lists in its XML reader
 * without a way to change that, so a list without the attribute would read as unordered. This
 * class therefore writes {@code <orderRelevant>true</orderRelevant>} into every list that lacks
 * the element. Lists that state a value keep it.
 */
final class XmlDefaults {

  /** Children of a list that follow {@code orderRelevant} in the XML schema. */
  private static final Set<String> AFTER_ORDER_RELEVANT = Set.of(
      "semanticIdListElement", "typeValueListElement", "valueTypeListElement", "value");

  /** Not instantiable: static methods only. */
  private XmlDefaults() {}

  /**
   * Returns the document with {@code orderRelevant} made explicit in every submodel element list.
   *
   * <p>A document that is no well-formed XML is returned unchanged, so that AAS4J reports the
   * error in its own words.
   *
   * @param xml an AAS XML environment
   * @return the completed document, or the unchanged bytes if no list lacks the element
   * @throws IOException if the stream cannot be read
   */
  static InputStream withOrderRelevant(InputStream xml) throws IOException {
    byte[] content = xml.readAllBytes();
    Document document;
    try {
      document = parse(content);
    } catch (SAXException e) {
      return new ByteArrayInputStream(content);
    }
    List<Element> incomplete = listsWithoutOrderRelevant(document);
    if (incomplete.isEmpty()) {
      return new ByteArrayInputStream(content);
    }
    for (Element list : incomplete) {
      Element orderRelevant = document.createElementNS(list.getNamespaceURI(),
          qualified(list.getPrefix(), "orderRelevant"));
      orderRelevant.setTextContent("true");
      list.insertBefore(orderRelevant, firstChildAfterOrderRelevant(list));
    }
    return new ByteArrayInputStream(serialize(document));
  }

  /** All {@code submodelElementList} elements without an {@code orderRelevant} child. */
  private static List<Element> listsWithoutOrderRelevant(Document document) {
    NodeList lists = document.getElementsByTagNameNS("*", "submodelElementList");
    List<Element> result = new ArrayList<>();
    for (int i = 0; i < lists.getLength(); i++) {
      Element list = (Element) lists.item(i);
      if (childNamed(list, "orderRelevant") == null) {
        result.add(list);
      }
    }
    return result;
  }

  /** The first child element of {@code parent} with local name {@code name}, or null. */
  private static Element childNamed(Element parent, String name) {
    for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof Element e && name.equals(e.getLocalName())) {
        return e;
      }
    }
    return null;
  }

  /** The child before which {@code orderRelevant} belongs, or null to append it. */
  private static Node firstChildAfterOrderRelevant(Element list) {
    for (Node n = list.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof Element e && AFTER_ORDER_RELEVANT.contains(e.getLocalName())) {
        return e;
      }
    }
    return null;
  }

  private static String qualified(String prefix, String localName) {
    return prefix == null ? localName : prefix + ":" + localName;
  }

  /** Parses namespace-aware, without DTDs or external entities. */
  private static Document parse(byte[] content) throws IOException, SAXException {
    try {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setNamespaceAware(true);
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      factory.setXIncludeAware(false);
      factory.setExpandEntityReferences(false);
      DocumentBuilder builder = factory.newDocumentBuilder();
      builder.setErrorHandler(null);
      return builder.parse(new ByteArrayInputStream(content));
    } catch (ParserConfigurationException e) {
      throw new IOException("XML parser unavailable: " + e.getMessage(), e);
    }
  }

  private static byte[] serialize(Document document) throws IOException {
    try {
      TransformerFactory factory = TransformerFactory.newInstance();
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      factory.newTransformer().transform(new DOMSource(document), new StreamResult(out));
      return out.toByteArray();
    } catch (TransformerException e) {
      throw new IOException("cannot write XML: " + e.getMessage(), e);
    }
  }
}
