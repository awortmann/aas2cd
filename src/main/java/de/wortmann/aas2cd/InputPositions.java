package de.wortmann.aas2cd;

import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import javax.xml.XMLConstants;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.Locator;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Lines and columns of the elements of an AAS input, by JSON pointer into the environment as
 * aas2cd reads it. Findings about the environment name a JSON pointer; these positions turn it
 * into a place in the file.
 *
 * <p>For JSON the pointers come from the file itself. XML is read by AAS4J and serialized as
 * JSON; its positions are found by walking the XML and that JSON tree side by side: an XML
 * element named like a property of the current JSON object steps into it, an element inside a
 * JSON array is the next item, and any other element (a type name such as
 * {@code dataSpecificationIec61360}) stays at the current pointer. AASX packages are binary;
 * they have no positions.
 */
final class InputPositions {

  /**
   * A position in a text file.
   *
   * @param line line, from 1
   * @param column column, from 1
   */
  record Position(int line, int column) {}

  private static final ObjectMapper JSON = new ObjectMapper();

  private final Map<String, Position> byPointer;

  private InputPositions(Map<String, Position> byPointer) {
    this.byPointer = byPointer;
  }

  /** Positions of an input without text positions, such as an AASX package. */
  static final InputPositions NONE = new InputPositions(Map.of());

  /**
   * The position of a JSON pointer, or of its nearest ancestor that has one.
   *
   * @param pointer a JSON pointer such as {@code /submodels/0/idShort}
   * @return the position, or empty if neither it nor an ancestor is known
   */
  Optional<Position> of(String pointer) {
    String p = pointer;
    while (true) {
      Position position = byPointer.get(p);
      if (position != null || p.isEmpty()) {
        return Optional.ofNullable(position);
      }
      p = p.substring(0, Math.max(0, p.lastIndexOf('/')));
    }
  }

  /**
   * Positions in a JSON file: a property at its name, an array item at its first character.
   *
   * @param content the file content
   * @return the positions; empty if the content is no JSON
   */
  static InputPositions json(byte[] content) {
    Map<String, Position> positions = new HashMap<>();
    try (JsonParser parser = JSON.getFactory().createParser(content)) {
      for (JsonToken t = parser.nextToken(); t != null; t = parser.nextToken()) {
        if (t == JsonToken.END_OBJECT || t == JsonToken.END_ARRAY) {
          continue;
        }
        JsonLocation location = parser.currentTokenLocation();
        positions.putIfAbsent(parser.getParsingContext().pathAsPointer().toString(),
            new Position(location.getLineNr(), location.getColumnNr()));
      }
    } catch (IOException e) {
      // syntax errors are reported by the loader; keep the positions found so far
      return new InputPositions(positions);
    }
    return new InputPositions(positions);
  }

  /**
   * Positions in an XML file, matched to the JSON tree AAS4J made of it.
   *
   * @param content the file content
   * @param environment the environment read from it
   * @return the positions; empty if the content is no XML
   */
  static InputPositions xml(byte[] content, JsonNode environment) {
    Map<String, Position> positions = new HashMap<>();
    try {
      SAXParserFactory factory = SAXParserFactory.newInstance();
      factory.setNamespaceAware(true);
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      factory.newSAXParser().parse(AasLoader.stripBom(content),
          new XmlWalker(environment, positions));
    } catch (IOException | SAXException | ParserConfigurationException e) {
      // the loader has read the file; keep the positions found so far
      return new InputPositions(positions);
    }
    return new InputPositions(positions);
  }

  /** Walks XML elements and the JSON tree side by side and records the start of each element. */
  private static final class XmlWalker extends DefaultHandler {

    /** A JSON node and its pointer, with the number of XML children seen in an array. */
    private static final class Frame {
      final JsonNode node;
      final String pointer;
      int items;

      Frame(JsonNode node, String pointer) {
        this.node = node;
        this.pointer = pointer;
      }
    }

    private final Deque<Frame> stack = new ArrayDeque<>();
    private final Map<String, Position> positions;
    private Locator locator;

    XmlWalker(JsonNode environment, Map<String, Position> positions) {
      this.positions = positions;
      stack.push(new Frame(environment, ""));
    }

    @Override
    public void setDocumentLocator(Locator locator) {
      this.locator = locator;
    }

    @Override
    public void startElement(String uri, String localName, String qName, Attributes atts) {
      Frame parent = stack.element();
      Frame frame;
      if (parent.node.isArray()) {
        int index = parent.items;
        parent.items = index + 1;
        frame = new Frame(parent.node.path(index), parent.pointer + "/" + index);
      } else if (parent.node.has(localName)) {
        frame = new Frame(parent.node.get(localName), parent.pointer + "/" + escape(localName));
      } else {
        frame = new Frame(parent.node, parent.pointer);
      }
      if (locator != null) {
        positions.putIfAbsent(frame.pointer,
            new Position(locator.getLineNumber(), locator.getColumnNumber()));
      }
      stack.push(frame);
    }

    @Override
    public void endElement(String uri, String localName, String qName) {
      stack.pop();
    }

    /** A property name as JSON pointer segment. */
    private static String escape(String name) {
      return name.replace("~", "~0").replace("/", "~1");
    }
  }
}
