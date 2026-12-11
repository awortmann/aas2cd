package de.wortmann.aas2cd;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * U1: unit tests of {@link Naming}, the conversion of idShorts and values into CD4Code names.
 * The end-to-end tests (T10, T23) show the names in context; these tests pin down the rules,
 * including the edge cases that no IDTA template contains.
 */
@DisplayName("U1: Naming")
class NamingTest {

  /** Types are UpperCamelCase; separators split words, digits keep an underscore. */
  @DisplayName("Typnamen")
  @ParameterizedTest(name = "{0} -> {1}")
  @CsvSource({
      "milling-machine, MillingMachine",
      "nameplate-3-0-3, Nameplate_3_0_3",
      "Nameplate, Nameplate",
      "'Marking{00}', Marking",
      "'Marking__00__', Marking",
      "3DModel, N3DModel",
      "221-412, N221_412",
      "_internal, Internal",
      "'__', Element",
      "'', Element",
      "'---', Element",
      "class, Class",
      "string, String_",
      "Date, Date_"})
  void typeName(String raw, String expected) {
    assertEquals(expected, Naming.typeName(raw));
  }

  /** Members are lowerCamelCase; leading acronyms are lowered up to the next word. */
  @DisplayName("Membernamen")
  @ParameterizedTest(name = "{0} -> {1}")
  @CsvSource({
      "URIOfTheProduct, uriOfTheProduct",
      "ManufacturerName, manufacturerName",
      "ID, id",
      "IPAddress, ipAddress",
      "serial number, serialNumber",
      "class, class_",
      "Default, default_",
      "Record, record_",
      "'{00}', n00",
      "221-412, n221_412",
      "3DModel, n3DModel",
      "_internal, internal"})
  void memberName(String raw, String expected) {
    assertEquals(expected, Naming.memberName(raw));
  }

  /** A blank or missing idShort still yields a valid name. */
  @DisplayName("Fehlender idShort")
  @Test
  void missingIdShort() {
    assertEquals("Element", Naming.typeName(null));
    assertEquals("element", Naming.memberName(null));
    assertEquals("element", Naming.memberName("   "));
  }

  /** Enum constants are UPPER_SNAKE_CASE; a leading digit gets an underscore. */
  @DisplayName("Enum-Konstanten")
  @ParameterizedTest(name = "{0} -> {1}")
  @CsvSource({
      "Very high, VERY_HIGH",
      "OneDown, ONE_DOWN",
      "in progress, IN_PROGRESS",
      "Software/Firmware and Parameter Update, SOFTWARE_FIRMWARE_AND_PARAMETER_UPDATE",
      "HTTPServer, HTTP_SERVER",
      "5, _5",
      "' -- ', EMPTY",
      "on, ON"})
  void enumConstant(String value, String expected) {
    assertEquals(expected, Naming.enumConstant(value));
  }

  /** The last segment of a semanticId names a class only if it is an identifier. */
  @DisplayName("Name aus der semanticId")
  @ParameterizedTest(name = "{0} -> {1}")
  @CsvSource({
      "urn:example:cd:Point, Point",
      "https://example.org/aas/Point, Point",
      "https://admin-shell.io/idta/HierarchicalStructures/Node/1/0, ''",
      "0173-1#02-AAO677#002, ''",
      "urn:example:cd:Point_2D, Point_2D"})
  void nameFromSemanticId(String semanticId, String expected) {
    assertEquals(expected.isEmpty() ? Optional.empty() : Optional.of(expected),
        Naming.nameFromSemanticId(semanticId));
  }

  /** IDTA counter placeholders are removed, unless nothing would be left. */
  @DisplayName("IDTA-Platzhalter")
  @ParameterizedTest(name = "{0} -> {1}")
  @CsvSource({
      "'Marking{00}', Marking",
      "'Address__01__', Address",
      "'{00}', '{00}'",
      "Plain, Plain"})
  void stripPlaceholder(String idShort, String expected) {
    assertEquals(expected, Naming.stripPlaceholder(idShort));
  }

  /** Leading capitals are lowered; the last capital of an acronym starts the next word. */
  @DisplayName("Kleiner Anfangsbuchstabe")
  @ParameterizedTest(name = "{0} -> {1}")
  @CsvSource({
      "URIOfTheProduct, uriOfTheProduct",
      "ID, id",
      "Name, name",
      "name, name",
      "ABc, aBc"})
  void decapitalize(String s, String expected) {
    assertEquals(expected, Naming.decapitalize(s));
  }

  /**
   * Singular of list idShorts: irregular plurals (only as whole word, also as last word of a
   * camel-case name), suffix rules, else {@code Item} appended.
   */
  @DisplayName("Singular von Listennamen")
  @ParameterizedTest(name = "{0} -> {1}")
  @CsvSource({
      "Markings, Marking",
      "Properties, Property",
      "Addresses, Address",
      "Matches, Match",
      "Meshes, Mesh",
      "Boxes, Box",
      "Axes, Axis",
      "SubAxes, SubAxis",
      "sub_axes, sub_axis",
      "Taxes, Tax",
      "Children, Child",
      "Data, Datum",
      "Metadata, MetadataItem",
      "Class, ClassItem",
      "Equipment, EquipmentItem",
      "s, sItem",
      "'', Item"})
  void singular(String plural, String expected) {
    assertEquals(expected, Naming.singular(plural));
  }

  /** Without idShort the item class is still named. */
  @DisplayName("Singular ohne Namen")
  @Test
  void singularOfNull() {
    assertEquals("Item", Naming.singular(null));
  }
}
