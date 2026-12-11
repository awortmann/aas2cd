package de.wortmann.aas2cd;

import static de.wortmann.aas2cd.TestJson.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.CdModel.Association;
import de.wortmann.aas2cd.model.CdModel.Card;
import de.wortmann.aas2cd.model.CdModel.CdClass;
import de.wortmann.aas2cd.model.CdModel.Stereotype;
import de.wortmann.aas2cd.model.TypeKey;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * U15: unit tests of {@link PlaceholderEnds}, which derives the ends of relationships that
 * point to the IDTA placeholder {@code IntentionallyEmpty}.
 */
@DisplayName("U15: PlaceholderEnds")
class PlaceholderEndsTest {

  private static final JsonNode PLACEHOLDER = json("{'type': 'ExternalReference', 'keys': "
      + "[{'type': 'GlobalReference', "
      + "'value': 'https://admin-shell.io/SMT/General/IntentionallyEmpty'}]}");
  private static final JsonNode OTHER = json("{'type': 'ModelReference', 'keys': "
      + "[{'type': 'Submodel', 'value': 'urn:sm'}, {'type': 'Entity', 'value': 'Missing'}]}");

  private static CdClass newClass(CdModel cd, String name, String stereotype) {
    CdClass c = cd.createClass(TypeKey.builtin(name), name);
    if (stereotype != null) {
      c.addStereotype(Stereotype.of(stereotype));
    }
    return c;
  }

  /** Only a reference with exactly one key ending in the placeholder suffix is one. */
  @DisplayName("Platzhalter erkennen")
  @Test
  void isPlaceholder() {
    assertTrue(PlaceholderEnds.isPlaceholder(PLACEHOLDER));
    assertFalse(PlaceholderEnds.isPlaceholder(OTHER));
    assertFalse(PlaceholderEnds.isPlaceholder(json("{'keys': []}")));
    assertFalse(PlaceholderEnds.isPlaceholder(json("{}").path("first")));
    // a placeholder as last of several keys is a model reference into something else
    assertFalse(PlaceholderEnds.isPlaceholder(json("{'keys': [{'value': 'urn:sm'}, "
        + "{'value': 'https://admin-shell.io/SMT/General/IntentionallyEmpty'}]}")));
  }

  /**
   * Derivable: owner is an Entity, at least one end is open, and every open end is a
   * placeholder.
   */
  @DisplayName("Ableitbarkeit")
  @Test
  void derivable() {
    CdModel cd = new CdModel("M");
    CdClass entity = newClass(cd, "Line", "entity");
    CdClass collection = newClass(cd, "Notes", "collection");
    Optional<CdClass> none = Optional.empty();
    Optional<CdClass> line = Optional.of(entity);
    assertTrue(PlaceholderEnds.derivable(entity, PLACEHOLDER, none, PLACEHOLDER, none));
    assertTrue(PlaceholderEnds.derivable(entity, PLACEHOLDER, none, OTHER, line));
    assertTrue(PlaceholderEnds.derivable(entity, OTHER, line, PLACEHOLDER, none));
    // nothing open: an ordinary relationship
    assertFalse(PlaceholderEnds.derivable(entity, OTHER, line, OTHER, line));
    // an open end that is no placeholder
    assertFalse(PlaceholderEnds.derivable(entity, PLACEHOLDER, none, OTHER, none));
    // not inside an Entity
    assertFalse(PlaceholderEnds.derivable(collection, PLACEHOLDER, none, PLACEHOLDER, none));
  }

  /**
   * First end: the owner. Second end: the owner's only child Entity class; the owner if there
   * is none, several, or only children that are no Entities.
   */
  @DisplayName("Enden ableiten")
  @Test
  void derive() {
    CdModel cd = new CdModel("M");
    CdClass line = newClass(cd, "Line", "entity");
    CdClass station = newClass(cd, "Station", "entity");
    CdClass cell = newClass(cd, "Cell", "entity");
    CdClass robot = newClass(cd, "Robot", "entity");
    CdClass conveyor = newClass(cd, "Conveyor", "entity");
    CdClass data = newClass(cd, "Data", "collection");
    cd.addAssociation(Association.composition(line, station, "stations", Card.MANY));
    cd.addAssociation(Association.composition(line, station, "spare", Card.OPTIONAL));
    cd.addAssociation(Association.composition(line, data, "data", Card.ONE));
    cd.addAssociation(Association.composition(cell, robot, "robot", Card.ONE));
    cd.addAssociation(Association.composition(cell, conveyor, "conveyor", Card.ONE));
    cd.addAssociation(Association.directed(station, robot, "uses", Card.ONE));

    assertSame(line, PlaceholderEnds.derive(cd, line, true));
    // two compositions to the same class count once; the collection does not count
    assertSame(station, PlaceholderEnds.derive(cd, line, false));
    assertEquals(Optional.of(station), PlaceholderEnds.childEntity(cd, line));
    // several child Entity classes
    assertSame(cell, PlaceholderEnds.derive(cd, cell, false));
    assertEquals(Optional.empty(), PlaceholderEnds.childEntity(cd, cell));
    // only a plain association, no composition
    assertSame(station, PlaceholderEnds.derive(cd, station, false));
  }
}
