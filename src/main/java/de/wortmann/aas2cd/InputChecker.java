package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.AasJson.text;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.InputFinding.Severity;
import de.wortmann.aas2cd.InputPositions.Position;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import javax.xml.stream.XMLStreamException;
import org.xml.sax.SAXParseException;

/**
 * Finds problems in an AAS input file, with their position in the file. aas2cd translates
 * the input anyway; the findings tell where it deviates from the metamodel.
 *
 * <p>Checked are:
 * <ul>
 *   <li>the JSON schema of the metamodel (rule {@code schema}; an empty list and an empty
 *       text of a multi-language value, which the schema forbids but many tools write, are only
 *       warnings, rules {@code empty-list} and {@code empty-text}),</li>
 *   <li>the form of idShorts (AASd-002) and their uniqueness among siblings (AASd-022), and
 *       unique ids of identifiables (rule {@code unique-id}),</li>
 *   <li>the items of lists against {@code typeValueListElement} (AASd-108) and
 *       {@code valueTypeListElement} (AASd-109),</li>
 *   <li>values of properties and ranges against their {@code valueType} (rule
 *       {@code value-type}) and the order of the bounds of a range (rule {@code range-order}),
 *       </li>
 *   <li>the value of cardinality qualifiers (rule {@code cardinality}, a warning: aas2cd then
 *       assumes multiplicity 1),</li>
 *   <li>the key chains of references (AASd-121 to AASd-128) and the external subject ids of
 *       specific asset ids (AASd-133), see {@code ReferenceRules}.</li>
 * </ul>
 *
 * <p>Positions are lines and columns in JSON and XML files; AASX packages have none.
 */
public final class InputChecker {

  /**
   * AASd-002 without the schema's flaw: the schema's pattern requires two characters, while
   * the constraint allows a single letter.
   */
  private static final Pattern ID_SHORT = Pattern.compile("[a-zA-Z]([a-zA-Z0-9_-]*[a-zA-Z0-9_])?");

  /** Values of the cardinality qualifier that aas2cd understands. */
  private static final Set<String> CARDINALITIES =
      Set.of("One", "ZeroToOne", "ZeroToMany", "OneToMany");

  /** Properties that hold the child elements of an element. */
  private static final List<String> CHILDREN =
      List.of("submodelElements", "value", "statements", "annotations");

  /** Properties that hold the variables of an operation. */
  private static final List<String> VARIABLES =
      List.of("inputVariables", "outputVariables", "inoutputVariables");

  /** Top-level sections of an environment. */
  private static final List<String> SECTIONS =
      List.of("assetAdministrationShells", "submodels", "conceptDescriptions");

  private final String file;
  private final JsonNode environment;
  private final InputPositions positions;
  private final List<InputFinding> findings = new ArrayList<>();

  private InputChecker(String file, JsonNode environment, InputPositions positions) {
    this.file = file;
    this.environment = environment;
    this.positions = positions;
  }

  /**
   * Checks an input file that {@link AasLoader} has read.
   *
   * @param fileName name of the file; its format is detected as by the loader
   * @param content the file content
   * @param environment the environment the loader read from it
   * @return the findings, errors and warnings, by position in the file
   */
  public static List<InputFinding> check(String fileName, byte[] content, JsonNode environment) {
    InputPositions positions;
    try {
      positions = switch (AasLoader.Format.detect(fileName, content)) {
        case JSON -> InputPositions.json(content);
        case XML -> InputPositions.xml(content, environment);
        case AASX -> InputPositions.NONE;
      };
    } catch (IOException e) {
      positions = InputPositions.NONE;
    }
    InputChecker checker = new InputChecker(fileName, environment, positions);
    checker.schema();
    checker.identifiables();
    ReferenceRules.check(environment, checker::add);
    // stable: findings without position (AASX) keep the order of the checks
    checker.findings.sort(Comparator.comparingInt(InputFinding::line)
        .thenComparingInt(InputFinding::column));
    return List.copyOf(checker.findings);
  }

  /**
   * An error that prevented {@link AasLoader} from reading a file, as a finding with the
   * position the parser names, so that it can be marked like the others. Inside an AASX
   * package the position is that of the environment part, which is not the file itself; it is
   * then given in the message only.
   *
   * @param fileName name of the file
   * @param error the exception the loader threw
   * @return the finding, or empty if the error names no position
   */
  public static Optional<InputFinding> ofLoadError(String fileName, Throwable error) {
    for (Throwable t = error; t != null; t = t.getCause()) {
      Optional<Position> position = parserPosition(t);
      if (position.isPresent()) {
        String message = firstLine(error.getMessage());
        if (message.startsWith(fileName + ": ")) {
          message = message.substring(fileName.length() + 2);
        }
        if (fileName.toLowerCase(Locale.ROOT).endsWith(".aasx")) {
          return Optional.of(new InputFinding(Severity.ERROR, "syntax", fileName, "", "", 0, 0,
              message + " (line " + position.get().line() + ", column "
                  + position.get().column() + " of the environment part)"));
        }
        return Optional.of(new InputFinding(Severity.ERROR, "syntax", fileName, "", "",
            position.get().line(), position.get().column(), message));
      }
    }
    return Optional.empty();
  }

  /** Line and column of a JSON, SAX or StAX parser error. */
  private static Optional<Position> parserPosition(Throwable t) {
    if (t instanceof JsonProcessingException j && j.getLocation() != null) {
      return Optional.of(new Position(j.getLocation().getLineNr(),
          j.getLocation().getColumnNr()));
    }
    if (t instanceof SAXParseException s) {
      return Optional.of(new Position(s.getLineNumber(), s.getColumnNumber()));
    }
    if (t instanceof XMLStreamException x && x.getLocation() != null) {
      return Optional.of(new Position(x.getLocation().getLineNumber(),
          x.getLocation().getColumnNumber()));
    }
    return Optional.empty();
  }

  private static String firstLine(String text) {
    String t = String.valueOf(text);
    int end = t.indexOf('\n');
    return (end < 0 ? t : t.substring(0, end)).strip();
  }

  // ---------------------------------------------------------------------------------------------
  // JSON schema
  // ---------------------------------------------------------------------------------------------

  /** Violations of the JSON schema, except the idShort pattern, which AASd-002 checks. */
  private void schema() {
    for (InputSchema.Violation v : InputSchema.validate(environment)) {
      String property = v.pointer().substring(v.pointer().lastIndexOf('/') + 1);
      if ("pattern".equals(v.keyword()) && "idShort".equals(property)) {
        continue;
      }
      switch (v.keyword()) {
        case "minItems" -> emptyList(v.pointer(), property);
        case "enum" -> add(Severity.ERROR, "schema", v.pointer(), "\""
            + environment.at(v.pointer()).asText() + "\" is not a valid " + property);
        case "minLength" -> emptyString(v.pointer(), property);
        default -> add(Severity.ERROR, "schema", v.pointer(), v.message());
      }
    }
  }

  /**
   * An empty list where the schema wants at least one item. This is only a warning, since many
   * tools write empty lists, except for the keys of a reference: a reference without keys
   * refers to nothing.
   */
  private void emptyList(String pointer, String property) {
    if ("keys".equals(property)) {
      add(Severity.ERROR, "schema", pointer,
          "reference without keys; the metamodel requires at least one key");
    } else {
      add(Severity.WARNING, "empty-list", pointer, "empty list " + property
          + "; the metamodel requires at least one item or no " + property);
    }
  }

  /**
   * An empty string where the schema wants at least one character. In the text of a language
   * string (multi-language property, description, display name, IEC 61360 names) this is only
   * a warning: many tools write an empty text for a language they have no text for.
   */
  private void emptyString(String pointer, String property) {
    String parent = pointer.substring(0, pointer.lastIndexOf('/'));
    JsonNode language = environment.at(parent).path("language");
    if ("text".equals(property) && language.isTextual()) {
      add(Severity.WARNING, "empty-text", pointer, "empty text for language \""
          + language.asText() + "\"; the metamodel requires at least one character or no entry "
          + "for this language");
    } else {
      add(Severity.ERROR, "schema", pointer, "empty " + property
          + "; the metamodel requires at least one character");
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Constraints and values
  // ---------------------------------------------------------------------------------------------

  /** Shells, submodels and concept descriptions: ids, idShorts, and the submodel elements. */
  private void identifiables() {
    Map<String, String> ids = new HashMap<>();
    for (String section : SECTIONS) {
      JsonNode items = environment.path(section);
      for (int i = 0; i < items.size(); i++) {
        String pointer = "/" + section + "/" + i;
        JsonNode item = items.get(i);
        text(item, "id").ifPresent(id -> {
          String first = ids.putIfAbsent(id, pointer);
          if (first != null) {
            add(Severity.ERROR, "unique-id", pointer + "/id", "id " + id + " is also used by "
                + elementPath(first));
          }
        });
        idShort(item, pointer);
        qualifiers(item, pointer);
        elements(item.path("submodelElements"), pointer + "/submodelElements");
      }
    }
  }

  /** A list of submodel elements: unique idShorts, then each element. */
  private void elements(JsonNode list, String pointer) {
    Map<String, Integer> seen = new HashMap<>();
    for (int i = 0; i < list.size(); i++) {
      JsonNode e = list.get(i);
      String p = pointer + "/" + i;
      Optional<String> idShort = text(e, "idShort");
      if (idShort.isPresent() && seen.putIfAbsent(idShort.get(), i) != null) {
        add(Severity.ERROR, "AASd-022", p + "/idShort", "idShort " + idShort.get()
            + " is used twice among its siblings");
      }
      element(e, p);
    }
  }

  /** One submodel element and, recursively, its children. */
  private void element(JsonNode e, String pointer) {
    idShort(e, pointer);
    qualifiers(e, pointer);
    switch (text(e, "modelType").orElse("")) {
      case "Property" -> value(e, pointer, "value");
      case "Range" -> range(e, pointer);
      case "SubmodelElementList" -> list(e, pointer);
      default -> { }
    }
    for (String property : CHILDREN) {
      if (e.path(property).isArray() && e.path(property).path(0).has("modelType")) {
        elements(e.path(property), pointer + "/" + property);
      }
    }
    for (String property : VARIABLES) {
      JsonNode variables = e.path(property);
      for (int i = 0; i < variables.size(); i++) {
        element(variables.get(i).path("value"), pointer + "/" + property + "/" + i + "/value");
      }
    }
  }

  /** AASd-002: idShort starts with a letter, has letters, digits, _ and -, ends without -. */
  private void idShort(JsonNode e, String pointer) {
    text(e, "idShort").filter(s -> !ID_SHORT.matcher(s).matches()).ifPresent(s ->
        add(Severity.ERROR, "AASd-002", pointer + "/idShort", "idShort \"" + s
            + "\" must start with a letter and contain only letters, digits, _ and -, "
            + "not ending with -"));
  }

  /** Cardinality qualifiers with a value aas2cd does not understand. */
  private void qualifiers(JsonNode e, String pointer) {
    JsonNode qualifiers = e.path("qualifiers");
    for (int i = 0; i < qualifiers.size(); i++) {
      JsonNode q = qualifiers.get(i);
      String type = text(q, "type").orElse("");
      String value = text(q, "value").orElse("");
      if (Qualifiers.CARDINALITY_TYPES.contains(type) && !CARDINALITIES.contains(value)) {
        add(Severity.WARNING, "cardinality", pointer + "/qualifiers/" + i + "/value",
            type + " \"" + value + "\" is none of One, ZeroToOne, ZeroToMany, OneToMany; "
                + "aas2cd assumes One");
      }
    }
  }

  /** A value against the element's valueType. */
  private void value(JsonNode e, String pointer, String property) {
    String valueType = text(e, "valueType").orElse("xs:string");
    text(e, property).filter(v -> !v.isEmpty())
        .ifPresent(v -> XsdValues.problem(valueType, v).ifPresent(reason ->
            add(Severity.ERROR, "value-type", pointer + "/" + property,
                property + " \"" + v + "\" is " + reason)));
  }

  /** Both bounds of a range against its valueType, and min not above max. */
  private void range(JsonNode e, String pointer) {
    value(e, pointer, "min");
    value(e, pointer, "max");
    String valueType = text(e, "valueType").orElse("xs:string");
    Optional<String> min = text(e, "min").filter(v -> XsdValues.problem(valueType, v).isEmpty());
    Optional<String> max = text(e, "max").filter(v -> XsdValues.problem(valueType, v).isEmpty());
    if (min.isPresent() && max.isPresent()) {
      XsdValues.compare(valueType, min.get(), max.get()).filter(c -> c > 0).ifPresent(c ->
          add(Severity.ERROR, "range-order", pointer + "/min", "min " + min.get()
              + " is greater than max " + max.get()));
    }
  }

  /** AASd-108 and AASd-109: the items of a list have the declared type and value type. */
  private void list(JsonNode list, String pointer) {
    String type = text(list, "typeValueListElement").orElse("");
    Optional<String> valueType = text(list, "valueTypeListElement");
    JsonNode items = list.path("value");
    for (int i = 0; i < items.size(); i++) {
      JsonNode item = items.get(i);
      String p = pointer + "/value/" + i;
      String itemType = text(item, "modelType").orElse("");
      if (!type.isEmpty() && !"SubmodelElement".equals(type) && !type.equals(itemType)
          && !("DataElement".equals(type) && isDataElement(itemType))) {
        add(Severity.ERROR, "AASd-108", p + "/modelType", "list item is a " + itemType
            + ", but typeValueListElement is " + type);
      }
      Optional<String> itemValueType = text(item, "valueType");
      if (valueType.isPresent() && itemValueType.isPresent()
          && !valueType.get().equals(itemValueType.get())) {
        add(Severity.ERROR, "AASd-109", p + "/valueType", "list item has valueType "
            + itemValueType.get() + ", but valueTypeListElement is " + valueType.get());
      }
    }
    if (valueType.isEmpty() && ("Property".equals(type) || "Range".equals(type))) {
      add(Severity.ERROR, "AASd-109", pointer, "a list of " + type
          + " needs valueTypeListElement");
    }
  }

  private static boolean isDataElement(String modelType) {
    return Set.of("Property", "MultiLanguageProperty", "Range", "File", "Blob",
        "ReferenceElement").contains(modelType);
  }

  // ---------------------------------------------------------------------------------------------
  // Findings
  // ---------------------------------------------------------------------------------------------

  private void add(Severity severity, String rule, String pointer, String message) {
    Optional<Position> position = positions.of(pointer);
    findings.add(new InputFinding(severity, rule, file, pointer, elementPath(pointer),
        position.map(Position::line).orElse(0), position.map(Position::column).orElse(0),
        message));
  }

  /**
   * The readable path of the element a pointer leads to: the idShorts along the way, an item
   * without idShort as {@code [i]} after its list, and a property of the element in
   * parentheses, e.g. {@code Machine/Axes[1] (valueType)}.
   *
   * @param pointer a JSON pointer into the environment
   * @return the path; empty if the pointer leads to no element
   */
  String elementPath(String pointer) {
    List<String> names = new ArrayList<>();
    List<String> rest = new ArrayList<>();
    JsonNode node = environment;
    for (String segment : pointer.isEmpty() ? new String[0] : pointer.substring(1).split("/")) {
      boolean item = node.isArray();
      node = item ? node.path(Integer.parseInt(segment)) : node.path(unescape(segment));
      if (step(node, item, segment, names)) {
        rest.clear();
      } else if (!item && !node.isMissingNode()) {
        rest.add(unescape(segment));
      }
    }
    String path = String.join("/", names);
    String property = String.join(".", rest);
    if (property.isEmpty() || names.isEmpty()) {
      return path;
    }
    return path + " (" + property + ")";
  }

  /**
   * Adds the name of an element to the path: its idShort, or {@code [i]} after the list for an
   * item without idShort.
   *
   * @return false if the node is no element
   */
  private static boolean step(JsonNode node, boolean item, String segment, List<String> names) {
    Optional<String> idShort = text(node, "idShort");
    if (idShort.isEmpty() && !(item && node.has("modelType"))) {
      return false;
    }
    if (idShort.isEmpty() && !names.isEmpty()) {
      names.set(names.size() - 1, names.get(names.size() - 1) + "[" + segment + "]");
    } else {
      names.add(idShort.orElse("[" + segment + "]"));
    }
    return true;
  }

  private static String unescape(String segment) {
    return segment.replace("~1", "/").replace("~0", "~");
  }
}
