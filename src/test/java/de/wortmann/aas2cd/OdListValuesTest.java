package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Attribute;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.OdModel;
import de.wortmann.aas2cd.model.OdModel.ListValue;
import de.wortmann.aas2cd.model.OdModel.Literal;
import de.wortmann.aas2cd.model.OdModel.ObjectValue;
import de.wortmann.aas2cd.model.OdModel.OdObject;
import de.wortmann.aas2cd.model.OdModel.Value;
import de.wortmann.aas2cd.model.TypeKey;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U11: unit tests of {@link OdListValues}: values of lists and lists of lists, objects for
 * collections in inner lists, and the notes for items that have no place in the class.
 */
@DisplayName("U11: OdListValues")
class OdListValuesTest {

  private CdClass geometry;
  private OdContext ctx;
  private OdObject owner;
  /** Element paths the filler was called with. */
  private final List<String> filled = new ArrayList<>();
  private OdListValues lists;

  /**
   * Class {@code Geometry} with {@code matrix: List<List<Double>>}, {@code polygons:
   * List<List<Point>>}, {@code tags: List<String>}, {@code notes: List<MultiLanguageText>} and
   * {@code ghosts: List<List<Ghost>>} (no class {@code Ghost}). The filler records its calls
   * instead of filling the objects.
   */
  @BeforeEach
  void setUp() {
    CdModel cd = new CdModel("Geometry");
    geometry = cd.createClass(TypeKey.builtin("Geometry"), "Geometry");
    cd.createClass(TypeKey.builtin("Point"), "Point");
    CdClass text = cd.createClass(TypeKey.builtin("MultiLanguageText"), "MultiLanguageText");
    text.attributes.put("texts", new Attribute("texts", "Map<String, String>", Card.ONE));
    for (String[] a : new String[][] {{"matrix", "List<Double>"}, {"polygons", "List<Point>"},
        {"tags", "String"}, {"notes", "MultiLanguageText"}, {"ghosts", "List<Ghost>"}}) {
      geometry.attributes.put(a[0], new Attribute(a[0], a[1], Card.MANY));
    }
    ctx = new OdContext(cd, new OdModel("GeometryInstances", "instances", "Geometry"));
    owner = ctx.object("Geometry", geometry);
    lists = new OdListValues(ctx, (o, element, path) -> filled.add(path));
  }

  private ListValue of(String attribute, String items) {
    return lists.of(owner, geometry.attributes.get(attribute), json(items), "sm|" + attribute,
        attribute);
  }

  private static String property(String valueType, String value) {
    return "{'modelType': 'Property', 'valueType': '" + valueType + "', 'value': '" + value
        + "'}";
  }

  private static String inner(String... items) {
    return "{'modelType': 'SubmodelElementList', 'value': [" + String.join(", ", items) + "]}";
  }

  /** A flat list of properties: values in the notation of the attribute's type. */
  @DisplayName("Flache Liste")
  @Test
  void flat() {
    assertEquals(new ListValue(List.of(new Literal("\"a\""), new Literal("\"b\""))),
        of("tags", "[" + property("xs:string", "a") + ", " + property("xs:string", "b") + "]"));
  }

  /** Properties without value are skipped. */
  @DisplayName("Ohne Wert")
  @Test
  void missingValue() {
    assertEquals(new ListValue(List.of(new Literal("\"a\""))), of("tags",
        "[" + property("xs:string", "a") + ", {'modelType': 'Property'}]"));
  }

  /** A list of lists: nested list values in the innermost type, also empty inner lists. */
  @DisplayName("Liste von Listen")
  @Test
  void nested() {
    ListValue value = of("matrix", "[" + inner(property("xs:double", "1"),
        property("xs:double", "2.5e0")) + ", " + inner() + "]");
    assertEquals(new ListValue(List.of(
        new ListValue(List.of(new Literal("1"), new Literal("2.5"))),
        new ListValue(List.of()))), value);
    assertTrue(ctx.od().warnings.isEmpty(), ctx.od().warnings::toString);
  }

  /**
   * Collections in inner lists become objects of the innermost type, named after attribute and
   * indices, registered under their element path and filled by the filler; they are values,
   * not elements of the diagram.
   */
  @DisplayName("Collections in inneren Listen")
  @Test
  void objectsInInnerLists() {
    String point = "{'modelType': 'SubmodelElementCollection', 'value': []}";
    ListValue value = of("polygons", "[" + inner(point, point) + ", " + inner(point) + "]");
    List<OdObject> objects = new ArrayList<>();
    for (Value list : value.items()) {
      ((ListValue) list).items().forEach(v -> objects.add(((ObjectValue) v).object()));
    }
    assertEquals(List.of("polygons_0_0", "polygons_0_1", "polygons_1_0"),
        objects.stream().map(o -> o.name).toList());
    assertTrue(objects.stream().allMatch(o -> o.type.name.equals("Point")));
    assertEquals(List.of("sm|polygons|0|0", "sm|polygons|0|1", "sm|polygons|1|0"), filled);
    assertSame(objects.get(1), ctx.objectAt("sm|polygons|0|1").orElseThrow());
    assertEquals(List.of(owner), ctx.od().objects);
  }

  /** Without a class for the innermost type, collections are omitted with a note. */
  @DisplayName("Fehlende Elementklasse")
  @Test
  void missingClass() {
    ListValue value = of("ghosts", "[" + inner("{'modelType': 'Entity', 'statements': []}")
        + "]");
    assertEquals(new ListValue(List.of(new ListValue(List.of()))), value);
    assertEquals(List.of("geometry.ghosts: type Ghost is no class; Entity omitted"),
        ctx.od().warnings);
    assertTrue(filled.isEmpty());
  }

  /** Multi-language items become MultiLanguageText objects, if the attribute has that type. */
  @DisplayName("Mehrsprachige Elemente")
  @Test
  void multiLanguage() {
    String item = "{'modelType': 'MultiLanguageProperty', 'value': "
        + "[{'language': 'en', 'text': 'hi'}]}";
    ListValue notes = of("notes", "[" + item + "]");
    assertEquals("MultiLanguageText",
        ((ObjectValue) notes.items().get(0)).object().type.name);
    assertEquals(new ListValue(List.of()), of("tags", "[" + item + "]"));
    assertEquals(List.of("geometry.tags: a multi-language value does not fit type String; "
        + "value omitted"), ctx.od().warnings);
  }

  /** Items of other types (references, ranges, ...) are omitted with a note. */
  @DisplayName("Andere Elementtypen")
  @Test
  void otherItems() {
    assertEquals(new ListValue(List.of()), of("tags", "[{'modelType': 'ReferenceElement'}]"));
    assertEquals(List.of("geometry.tags: list item of type ReferenceElement omitted"),
        ctx.od().warnings);
  }
}
