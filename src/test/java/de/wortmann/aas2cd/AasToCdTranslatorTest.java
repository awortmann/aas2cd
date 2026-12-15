package de.wortmann.aas2cd;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.wortmann.aas2cd.AasToCdTranslator.NamedEnvironment;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.OdModel;
import de.wortmann.aas2cd.model.OdModel.ListValue;
import de.wortmann.aas2cd.model.OdModel.Literal;
import de.wortmann.aas2cd.model.OdModel.ObjectValue;
import de.wortmann.aas2cd.model.OdModel.OdAttribute;
import de.wortmann.aas2cd.model.OdModel.OdObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of the AAS-to-CD4Code translation.
 *
 * <p>Each test case Tnn has its own folder {@code src/test/resources/tnn-...} with its input
 * files and a README.md that documents purpose, inputs and expected results. The overview is
 * in {@code src/test/resources/README.md}.
 */
@DisplayName("AAS -> CD4Code")
class AasToCdTranslatorTest {

  // ---------------------------------------------------------------------------------------------
  // Helpers
  // ---------------------------------------------------------------------------------------------

  /** Path of a file in the resource folder of a test case. */
  private static Path file(String testFolder, String fileName) {
    URL url = AasToCdTranslatorTest.class.getResource("/" + testFolder + "/" + fileName);
    if (url == null) {
      throw new IllegalArgumentException("missing test resource " + testFolder + "/" + fileName);
    }
    try {
      return Path.of(url.toURI());
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Loads the files of a test folder and translates them into one CD4Code text. */
  private static String translate(String name, AasToCdTranslator.Options options,
      String testFolder, String... fileNames) throws IOException {
    List<NamedEnvironment> envs = new ArrayList<>();
    for (String f : fileNames) {
      envs.add(new NamedEnvironment(f, AasLoader.load(file(testFolder, f))));
    }
    CdModel cd = new AasToCdTranslator(options).translate(name, envs);
    return CdPrinter.print(cd);
  }

  /**
   * Like {@link #translate(String, AasToCdTranslator.Options, String, String...)}, with diagram
   * name {@code Test} and default options.
   */
  private static String translate(String testFolder, String... fileNames) throws IOException {
    return translate("Test", AasToCdTranslator.Options.defaults(), testFolder, fileNames);
  }

  /** Asserts that MontiCore accepts the text as CD4Code; reports all findings otherwise. */
  private static void assertValid(String cd) {
    CdValidator.Result r = CdValidator.validate(cd);
    assertTrue(r.isValid(), () -> "invalid CD4Code:\n" + r.findings().stream()
        .map(Object::toString).collect(Collectors.joining("\n")) + "\n" + cd);
  }

  /** Asserts that {@code expected} occurs verbatim; shows the whole text otherwise. */
  private static void assertContains(String cd, String expected) {
    assertTrue(cd.contains(expected), () -> "expected <" + expected + "> in\n" + cd);
  }

  /**
   * Order-independent normal form of a printed class diagram: every class with the sorted set
   * of its member lines, plus the sorted associations and comments. The generated header
   * comment (which names the input files) is dropped. Two diagrams with equal normal form
   * differ at most in the order of classes, members and associations.
   */
  static TreeSet<String> normalForm(String cd) {
    TreeSet<String> result = new TreeSet<>();
    String body = cd.substring(cd.indexOf("classdiagram"));
    String currentClass = null;
    List<String> members = new ArrayList<>();
    for (String raw : body.lines().toList()) {
      String line = raw.strip();
      if (line.isEmpty() || line.startsWith("classdiagram")) {
        continue;
      }
      if (currentClass != null) {
        if (line.equals("}")) {
          members.sort(null);
          result.add(currentClass + " " + members);
          currentClass = null;
          members.clear();
        } else {
          members.add(line);
        }
      } else if (line.endsWith("{")) {
        currentClass = line;
      } else if (!line.equals("}")) {
        result.add(line);
      }
    }
    return result;
  }

  /** Asserts that two diagrams are equal up to the order of their elements. */
  private static void assertSameDiagram(String expected, String actual) {
    assertEquals(normalForm(expected), normalForm(actual),
        () -> "diagrams differ\n--- expected:\n" + expected + "\n--- actual:\n" + actual);
  }

  // ---------------------------------------------------------------------------------------------
  // T1 - T10: translation of AAS JSON
  // ---------------------------------------------------------------------------------------------

  /** T1: every input file on its own yields valid CD4Code. */
  @DisplayName("T1: jede Eingabedatei ergibt gültiges CD4Code")
  @ParameterizedTest(name = "T1: {0}")
  @ValueSource(strings = {"nameplate-3-0-3.json", "nameplate-4-0-example.json",
      "contact-1-0-4.json", "hsebom-1-1-2.json", "milling-machine.json"})
  void producesValidCd4a(String fileName) throws IOException {
    assertValid(translate("t01-gueltig-je-datei", fileName));
  }

  /** T2: all 2^4 option combinations yield valid CD4Code for four files in one diagram. */
  @DisplayName("T2: alle Optionskombinationen ergeben gültiges CD4Code")
  @Test
  void allOptionCombinationsProduceValidCd4a() throws IOException {
    for (int bits = 0; bits < 16; bits++) {
      var o = new AasToCdTranslator.Options((bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0,
          (bits & 8) != 0);
      assertValid(translate("Test", o, "t02-optionskombinationen", "nameplate-3-0-3.json",
          "contact-1-0-4.json", "hsebom-1-1-2.json", "milling-machine.json"));
    }
  }

  /** T3: core mapping rules on the Digital Nameplate 3.0.3 template. */
  @DisplayName("T3: Digital Nameplate 3.0.3 (Template)")
  @Test
  void nameplateTemplate() throws IOException {
    String cd = translate("t03-nameplate-template", "nameplate-3-0-3.json");
    assertContains(cd, "MultiLanguageText manufacturerName;");
    assertContains(cd, "Optional<MultiLanguageText> manufacturerProductRoot;");
    assertContains(cd, "Optional<Date> dateOfManufacture;");
    assertContains(cd, "List<String> markingAdditionalText;");
    assertContains(cd, "valueType=\"xs:anyURI\">> String uriOfTheProduct;");
    assertContains(cd, "class Marking {");
    assertContains(cd, "composition Nameplate -> (markings) Marking [*];");
    assertContains(cd, "composition Nameplate -> (assetSpecificProperties) "
        + "AssetSpecificProperties [0..1];");
    // asset type as stereotype, global asset id as attribute
    assertContains(cd, "<<aas, assetKind=\"Type\", assetType=\"Type\">> class DigitalNameplateAAS "
        + "{\n    String globalAssetId;\n  }");
    assertContains(cd, "association [*] DigitalNameplateAAS -> (nameplate) Nameplate [1];");
  }

  /** T4: nested entities with equal semanticId become a self-composition. */
  @DisplayName("T4: HSEBoM 1.1.2 - rekursive Entities")
  @Test
  void recursiveEntitiesBecomeSelfComposition() throws IOException {
    String cd = translate("t04-hsebom-rekursion", "hsebom-1-1-2.json");
    assertContains(cd, "composition Node -> (node) Node [*];");
    assertContains(cd, "composition EntryNode -> (node) Node [1..*];");
    assertContains(cd, "Optional<Long> bulkCount;");
    // relations with placeholder ends: derived from the entity tree (details in T34)
    assertValid(cd);
    assertContains(cd, "<<semanticId=\"https://admin-shell.io/idta/HierarchicalStructures/"
        + "HasPart/1/0\", derivedEnds>> association hasPart [*] Node -> (hasPart) Node [*];");
    assertContains(cd, "derivedEnds>> association entryNodeHasPart [*] EntryNode -> (hasPart) "
        + "Node [*];");
    assertContains(cd, "derivedEnds>> association sameAs [*] Node -> (sameAs) Node [*];");
    assertContains(cd, "derivedEnds>> association isPartOf [*] Node -> (isPartOf) Node [*];");
    assertFalse(cd.contains("// EntryNode: relationship"), cd);
  }

  /** T5: IDTA counter placeholders are removed from names. */
  @DisplayName("T5: Contact Information 1.0.4 - IDTA-Platzhalter")
  @Test
  void idtaPlaceholdersAreStripped() throws IOException {
    String cd = translate("t05-idta-platzhalter", "contact-1-0-4.json");
    assertContains(cd, "composition ContactInformation -> (ipCommunication) IPCommunication [*];");
  }

  /** T6: instance model covering all element types missing in the templates. */
  @DisplayName("T6: Instanzmodell Fräsmaschine - alle Elementtypen")
  @Test
  void instanceModel() throws IOException {
    String cd = translate("t06-instanzmodell-fraesmaschine", "milling-machine.json");
    assertContains(cd, "classdiagram Test {");
    assertContains(cd, "class Axis {");
    assertContains(cd, "    double position;");
    assertContains(cd, "    Optional<Boolean> homed;");
    assertContains(cd, "    Optional<Double> travelMin;");
    assertContains(cd, "composition Axes -> (axes) Axis [1..*] {ordered};");
    assertContains(cd, "List<Integer> alarmCodes;");
    assertContains(cd, "<<entity, entityType=\"SelfManagedEntity\">> class Controller {");
    // a blob without value in an instance without template: optional (no cardinality qualifier)
    assertContains(cd, "<<blob, contentType=\"application/xml\">> Optional<String> configuration;");
    assertContains(cd, "<<valueType=\"xs:duration\">> String cycleTime;");
    assertContains(cd, "association [*] Operation -> (activeAxis) Axis [1];");
    assertContains(cd, "<<reference>> String manual;");
    assertContains(cd, "association controlledBy [*] Axes -> (controlledBy) Controller [*];");
    assertContains(cd, "    boolean startProgram(String program);");
    assertContains(cd, "String class_;");
    assertContains(cd, "referenced submodel urn:example:sm:missing is not part of the input");
  }

  /** T7: equal semanticIds across files yield one class; partial members become optional. */
  @DisplayName("T7: gleiche semanticId über Dateien -> eine Klasse")
  @Test
  void equalSemanticIdsAcrossFilesYieldOneClass() throws IOException {
    String cd = translate("t07-merge-ueber-dateien", "milling-machine.json",
        "milling-machine-2.json");
    assertEquals(1, cd.split("class Axis \\{", -1).length - 1, cd);
    assertContains(cd, "Optional<Double> maxSpeed;");
    assertContains(cd, "    String name;");
  }

  /** T8: without merging, each occurrence gets its own class. */
  @DisplayName("T8: ohne Merge getrennte Klassen")
  @Test
  void noMergeKeepsSeparateClasses() throws IOException {
    String cd = translate("Test", new AasToCdTranslator.Options(true, true, false, true),
        "t08-ohne-merge", "milling-machine.json", "milling-machine-2.json");
    assertTrue(cd.contains("class Axis {") && cd.contains("class Axis2 {"), cd);
    assertValid(cd);
  }

  /** T9: the validator reports type, CoCo and syntax errors. */
  @DisplayName("T9: Validator erkennt ungültige Diagramme")
  @ParameterizedTest(name = "T9: {0}")
  @ValueSource(strings = {"unbekannter-typ.cd", "rollenkonflikt.cd", "syntaxfehler.cd"})
  void validatorRejectsInvalidDiagrams(String fileName) throws IOException {
    String cd = Files.readString(file("t09-validator-negativ", fileName));
    assertFalse(CdValidator.validate(cd).isValid(), fileName);
  }

  /** T10: naming rules. */
  @DisplayName("T10: Namensregeln")
  @Test
  void naming() {
    assertEquals("uriOfTheProduct", Naming.decapitalize("URIOfTheProduct"));
    assertEquals("id", Naming.decapitalize("ID"));
    assertEquals("manufacturerName", Naming.decapitalize("ManufacturerName"));
    assertEquals("Axis", Naming.singular("Axes"));
    assertEquals("Address", Naming.singular("Addresses"));
    assertEquals("Property", Naming.singular("Properties"));
    assertEquals("Marking", Naming.singular("Markings"));
    assertEquals("MillingMachine", Naming.identifier("milling-machine", true));
    assertEquals("Nameplate_3_0", Naming.identifier("nameplate-3-0", true));
    assertEquals("class_", Naming.identifier("class", false));
    assertEquals("IPCommunication", Naming.stripPlaceholder("IPCommunication{00}"));
  }

  // ---------------------------------------------------------------------------------------------
  // T11 - T16: XML and AASX input
  // ---------------------------------------------------------------------------------------------

  /** T11: XML yields the same class diagram as the JSON serialization of the same template. */
  @DisplayName("T11: XML ergibt dasselbe Diagramm wie JSON")
  @Test
  void xmlEqualsJson() throws IOException {
    String fromXml = translate("t11-xml-nameplate", "nameplate-3-0-3.xml");
    String fromJson = translate("t11-xml-nameplate", "nameplate-3-0-3.json");
    assertValid(fromXml);
    assertSameDiagram(fromJson, fromXml);
    assertContains(fromXml, "composition Nameplate -> (markings) Marking [*];");
  }

  /** T12: each IDTA AASX package yields the same diagram as its JSON serialization. */
  @DisplayName("T12: AASX ergibt dasselbe Diagramm wie JSON")
  @ParameterizedTest(name = "T12: {0}")
  @ValueSource(strings = {"nameplate-3-0-3", "contact-1-0-4", "hsebom-1-1-2"})
  void aasxEqualsJson(String template) throws IOException {
    String fromAasx = translate("t12-aasx-templates", template + ".aasx");
    String fromJson = translate("t12-aasx-templates", template + ".json");
    assertValid(fromAasx);
    assertSameDiagram(fromJson, fromAasx);
  }

  /** T13: an AASX package for metamodel V3.1 is read and yields the V3.0 diagram. */
  @DisplayName("T13: AASX für Metamodell V3.1")
  @Test
  void aasxMetamodelV31() throws IOException {
    String v31 = translate("t13-aasx-metamodell-v31", "nameplate-3-0-3-v31.aasx");
    String v30 = translate("t13-aasx-metamodell-v31", "nameplate-3-0-3.aasx");
    assertValid(v31);
    assertSameDiagram(v30, v31);
  }

  /** T14: format detection by content, and readable errors for broken input. */
  @DisplayName("T14: Formaterkennung und Fehlermeldungen")
  @Test
  void formatDetection() throws IOException {
    // without a known extension, the format is detected from the content
    assertContains(translate("t14-formaterkennung", "milling-machine-json.dat"), "class Axis {");
    assertContains(translate("t14-formaterkennung", "nameplate-xml.dat"), "class Marking {");
    assertContains(translate("t14-formaterkennung", "hsebom-aasx.dat"), "class Node {");
    // broken input: IOException naming file and format
    IOException unknown = assertThrows(IOException.class,
        () -> AasLoader.load(file("t14-formaterkennung", "kein-aas.txt")));
    assertContains(unknown.getMessage(), "kein-aas.txt: unknown format");
    IOException xml = assertThrows(IOException.class,
        () -> AasLoader.load(file("t14-formaterkennung", "abgebrochen.xml")));
    assertContains(xml.getMessage(), "abgebrochen.xml: cannot read XML");
    IOException aasx = assertThrows(IOException.class,
        () -> AasLoader.load(file("t14-formaterkennung", "kaputt.aasx")));
    assertContains(aasx.getMessage(), "kaputt.aasx: cannot read AASX");
  }

  /** T15: JSON, XML and AASX inputs are combined into one valid diagram. */
  @DisplayName("T15: gemischte Formate in einem Diagramm")
  @Test
  void mixedFormats() throws IOException {
    String cd = translate("t15-gemischte-formate", "nameplate-3-0-3.aasx",
        "contact-1-0-4.xml", "milling-machine.json");
    assertValid(cd);
    assertContains(cd, "Generated by aas2cd from nameplate-3-0-3.aasx, contact-1-0-4.xml, "
        + "milling-machine.json.");
    assertContains(cd, "class Marking {");
    assertContains(cd, "class IPCommunication {");
    assertContains(cd, "class Axis {");
    // one shared data type for all multi-language properties of all inputs
    assertEquals(1, cd.split("class MultiLanguageText \\{", -1).length - 1, cd);
  }

  /** T16: command line with AASX input, exit codes for success and errors. */
  @DisplayName("T16: Kommandozeile")
  @Test
  void commandLine() throws IOException {
    // output goes to the build directory, which is writable wherever Maven runs
    Path tmp = Files.createDirectories(Path.of("target", "t16-kommandozeile"));
    Path out = tmp.resolve("hsebom.cd");
    Files.deleteIfExists(out);
    String input = file("t16-kommandozeile", "hsebom-1-1-2.aasx").toString();
    PrintStream originalErr = System.err;
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
    try {
      assertEquals(0, Aas2CdCli.run(new String[] {"-o", out.toString(), "-n", "BoM", input}));
      String cd = Files.readString(out);
      assertContains(cd, "classdiagram BoM {");
      assertContains(cd, "composition Node -> (node) Node [*];");
      assertEquals(3, Aas2CdCli.run(new String[] {tmp.resolve("fehlt.aasx").toString()}));
      assertEquals(2, Aas2CdCli.run(new String[] {"--unbekannt", input}));
      assertEquals(2, Aas2CdCli.run(new String[] {}));
      assertEquals(2, Aas2CdCli.run(new String[] {input, "-o"}));
    } finally {
      System.setErr(originalErr);
    }
    // --version: the version Maven filled into aas2cd.properties
    PrintStream originalOut = System.out;
    ByteArrayOutputStream stdout = new ByteArrayOutputStream();
    System.setOut(new PrintStream(stdout, true, StandardCharsets.UTF_8));
    try {
      assertEquals(0, Aas2CdCli.run("--version"));
      assertEquals(0, Aas2CdCli.run("-V", input));
    } finally {
      System.setOut(originalOut);
    }
    String version = stdout.toString(StandardCharsets.UTF_8);
    assertTrue(version.matches("(aas2cd \\d+\\.\\d+\\.\\d+(-SNAPSHOT)?\\R){2}"), version);
    assertEquals(Aas2CdCli.version(), version.lines().findFirst().orElseThrow()
        .substring("aas2cd ".length()));
    String messages = err.toString(StandardCharsets.UTF_8);
    assertContains(messages, "Wrote " + out);
    assertContains(messages, "error: ");
    assertContains(messages, "Unknown option --unbekannt");
    assertContains(messages, "Option -o needs a value");
  }

  // ---------------------------------------------------------------------------------------------
  // T17 - T18: operations become methods (CD4Code)
  // ---------------------------------------------------------------------------------------------

  /** T17: the operations of the IDTA Time Series Data template become methods. */
  @DisplayName("T17: Operationen im IDTA-Template Time Series Data")
  @Test
  void timeSeriesOperations() throws IOException {
    String cd = translate("t17-operationen-time-series", "time-series-data-1-1-3.json");
    assertValid(cd);
    assertContains(cd, "<<semanticId=\"https://admin-shell.io/idta/TimeSeries/ReadSegments/1/1\", "
        + "preferredName=\"ReadSegments\", shortName=\"ReadSegments\">> "
        + "Segment readSegments(Date timespanMin, Date timespanMax);");
    assertContains(cd, "Segments deriveSegment(Date timespanMin, Date timespanMax, "
        + "String samplingInterval, String aggregationMethod);");
    assertContains(cd, "Records readRecords(Date timespanMin, Date timespanMax);");
    // output collections without (correct) semanticId reuse the class of the same name
    assertEquals(1, cd.split(">> class Segments[ ;{]", -1).length - 1, cd);
    assertEquals(1, cd.split(">> class Records[ ;{]", -1).length - 1, cd);
    assertContains(cd, "reusing class Segments of the same name");
    assertContains(cd, "<<collection>> class Segment;");
  }

  /** T18: all signature rules of the Operation-to-method mapping. */
  @DisplayName("T18: Operationen - Signaturregeln")
  @Test
  void operationSignatures() throws IOException {
    String cd = translate("t18-operationen-signaturen", "operations.json");
    assertValid(cd);
    assertContains(cd, "<<semanticId=\"urn:example:semantics:Reset\">> void reset();");
    assertContains(cd, "    double getTemperature();");
    assertContains(cd, "    boolean startJob(Job job, Optional<Integer> priority);");
    assertEquals(1, cd.split("class Job \\{", -1).length - 1, cd);
    assertContains(cd, "    MeasureResult measure(Date windowMin, Date windowMax, "
        + "List<String> channels);");
    assertContains(cd, "<<operationResult>> class MeasureResult {\n    double mean;\n"
        + "    double max;\n  }");
    assertContains(cd, "<<inout=\"Offset\">> CalibrateResult calibrate(MultiLanguageText note, "
        + "double offset);");
    assertContains(cd, "<<operationResult>> class CalibrateResult {\n    double offset;\n  }");
    assertContains(cd, "    void upload(String program, String class_);");
    assertContains(cd, "    void setSpeed(double rpm);");
    // entity parameter reuses the entity class, reference parameter becomes String
    assertContains(cd, "    void assign(Station station, String target);");
    assertEquals(1, cd.split(">> class Station \\{", -1).length - 1, cd);
    assertContains(cd, "conflicting signatures void setSpeed(double rpm) and "
        + "void setSpeed(int rpm); keeping the first");
  }

  // ---------------------------------------------------------------------------------------------
  // T19 - T24: concept descriptions, enums, qualifiers, further element types, PlantUML
  // ---------------------------------------------------------------------------------------------

  /** T19: IEC 61360 information becomes stereotypes and definition comments. */
  @DisplayName("T19: IEC 61360 - Einheit, Datentyp, Definition")
  @Test
  void iec61360() throws IOException {
    String cd = translate("t19-iec61360", "iec61360.json");
    assertValid(cd);
    // all IEC 61360 fields of a concept description; English definition, wrapped at ~100 chars
    assertContains(cd, "    // Diameter of the cylindrical tool shank measured perpendicular to "
        + "the axis of rotation, used to\n    // select a matching collet or tool holder in the "
        + "machine tool spindle.\n    <<semanticId=\"urn:example:cd:ShankDiameter\", unit=\"mm\", "
        + "unitId=\"0173-1#05-AAA480#002\", dataType=\"REAL_MEASURE\", valueFormat=\"NR2..3.3\", "
        + "preferredName=\"shank diameter\">> double shankDiameter;");
    // embedded data specification without concept description
    assertContains(cd, "<<unit=\"kg\", dataType=\"REAL_MEASURE\", preferredName=\"Weight\">> "
        + "double weight;");
    // embedded data specification overrides the concept description (mm instead of m)
    assertContains(cd, "    // Overall length of the tool.\n    <<semanticId=\"urn:example:cd:Length\", "
        + "unit=\"mm\", dataType=\"REAL_MEASURE\", preferredName=\"Length\">> double length;");
    // German definition if there is no English one, as comment above the class
    assertContains(cd, "  // Tool: Werkzeug einer Werkzeugmaschine.\n  <<submodel");

    String off = translate("Test", new AasToCdTranslator.Options(true, true, true, false),
        "t19-iec61360", "iec61360.json");
    assertValid(off);
    assertContains(off, "<<semanticId=\"urn:example:cd:ShankDiameter\">> double shankDiameter;");
    assertFalse(off.contains("unit="), off);
    assertFalse(off.contains("Werkzeug"), off);
  }

  /** T20: value lists and FormChoices become enums. */
  @DisplayName("T20: Wertelisten werden Enums")
  @Test
  void valueListsBecomeEnums() throws IOException {
    String cd = translate("t20-wertelisten-enums", "enums.json");
    assertValid(cd);
    // IEC 61360 value list, merged over all properties with the same semanticId
    assertContains(cd, "<<semanticId=\"urn:example:cd:Priority\", preferredName=\"Priority\">> "
        + "Priority priority;");
    assertContains(cd, "  enum Priority {\n    LOW, MEDIUM, VERY_HIGH, HIGH, CRITICAL;\n  }");
    assertContains(cd, "  // Priority: VERY_HIGH = \"Very high\"");
    assertEquals(1, cd.split("enum Priority \\{", -1).length - 1, cd);
    // list of properties and operation parameter use the enum as well
    assertContains(cd, "List<Priority> priorities;");
    assertContains(cd, "void escalate(Priority newPriority);");
    // FormChoices qualifier
    assertContains(cd, "    Mode mode;");
    assertContains(cd, "  enum Mode {\n    AUTO, MANUAL, SEMI_AUTO;\n  }");
    // boolean properties keep their type
    assertContains(cd, "    boolean enabled;");
    assertFalse(cd.contains("enum Enabled"), cd);
    // constant names: separators, collisions, leading digits, camel case
    assertContains(cd, "  enum Code {\n    A_B, A_B_2, _5_AXIS, ONE_DOWN, IN_PROGRESS;\n  }");

    String hsebom = translate("t20-wertelisten-enums", "hsebom-1-1-2.json");
    assertValid(hsebom);
    assertContains(hsebom, "ArcheType archeType;");
    assertContains(hsebom, "  enum ArcheType {\n    FULL, ONE_DOWN, ONE_UP;\n  }");
  }

  /** T21: constraint and default qualifiers become stereotypes; editor hints are ignored. */
  @DisplayName("T21: Qualifier")
  @Test
  void qualifiers() throws IOException {
    String cd = translate("t21-qualifier", "qualifiers.json");
    assertValid(cd);
    assertContains(cd, "    <<allowedValue=\"[A-Z]{3}\">> String code;");
    assertContains(cd, "    <<allowedRange=\"[0, 100]\", defaultValue=\"50\", initialValue=\"0\">> "
        + "int percentage;");
    assertContains(cd, "    <<requiredLang=\"en, de\">> MultiLanguageText label;");
    assertContains(cd, "    <<accessMode=\"WriteOnly\">> String token;");
    assertContains(cd, "<<collection, eitherOr=\"phone or email\">> class Contact {");
    // legacy cardinality qualifiers
    assertContains(cd, "    List<String> tags;");
    assertContains(cd, "    Optional<String> note;");
    assertContains(cd, "    List<String> legacy;");
    // examples and editor hints are not part of the type
    assertFalse(cd.contains("ABC"), cd);
    assertFalse(cd.contains("fill in"), cd);
  }

  /** T22: Capability, BasicEventElement and AnnotatedRelationshipElement. */
  @DisplayName("T22: Capability, Event, annotierte Relation")
  @Test
  void capabilityAndEvent() throws IOException {
    String cd = translate("t22-capability-event", "capability-event.json");
    assertValid(cd);
    // capability: one class (merged by semanticId) with compositions from both owners
    assertContains(cd, "<<capability, semanticId=\"urn:example:cd:DrillingCapability\">> "
        + "class DrillingCapability;");
    assertContains(cd, "composition Drilling -> (drillingCapability) DrillingCapability [1];");
    assertContains(cd, "composition DrillingAgain -> (drillingCapability) DrillingCapability [1];");
    // relationships to and from the capability resolve
    assertContains(cd, "association realizedBy [*] DrillingCapability -> (realizedBy) DrillSkill [*];");
    assertContains(cd, "association requires [*] DrillSkill -> (requires) DrillingCapability [*];");
    assertContains(cd, "Capabilities.Requires: annotations of relationship not translated");
    // event: class with the state of the event, composed into the owner
    assertContains(cd, "<<event, direction=\"output\", state=\"on\", "
        + "observed=\"urn:example:sm:caps/Drilling/MaxDepth\", "
        + "messageTopic=\"machine/drilling/depth\">> class DepthExceeded {\n"
        + "    String observed;\n    EventDirection direction;\n    EventState state;\n"
        + "    Optional<String> messageTopic;\n    Optional<Date> lastUpdate;\n"
        + "    Optional<String> minInterval;\n    Optional<String> maxInterval;\n  }");
    assertContains(cd, "  enum EventDirection {\n    INPUT, OUTPUT;\n  }");
    assertContains(cd, "  enum EventState {\n    ON, OFF;\n  }");
    assertContains(cd, "composition Capabilities -> (depthExceeded) DepthExceeded [1];");
  }

  /** T23: lists of lists become nested lists. */
  @DisplayName("T23: Listen von Listen")
  @Test
  void listsOfLists() throws IOException {
    String cd = translate("t23-listen-von-listen", "lists.json");
    assertValid(cd);
    assertContains(cd, "    List<List<Double>> matrix;");
    assertContains(cd, "    List<List<Point>> polygons;");
    assertContains(cd, "<<collection, semanticId=\"urn:example:cd:Point\">> class Point {");
    assertContains(cd, "    List<List<List<Integer>>> cube;");
    assertContains(cd, "    List<List<String>> unknown;");
    assertContains(cd, "Geometry.Unknown: inner list without example; item type String");

    // instance values: nested list values, typed by the innermost type; collections in them
    // become named objects inside the list value
    String od = validObjectDiagram(translation("t23-listen-von-listen", "Lists",
        "lists-instance.json"));
    assertContains(od, "    matrix = [ [1.0, 2.5], [] ];");
    assertContains(od, "    polygons = [ [polygons_0_0:Point {\n      x = 0;\n      y = 0;\n"
        + "    }, polygons_0_1:Point {");
    assertContains(od, "], [polygons_1_0:Point {\n      x = 5;");
    assertContains(od, "    cube = [ [ [1, 2] ] ];");
    assertFalse(od.contains("Notes:"), od);
  }

  /** T24: PlantUML rendering, directly and via the command line. */
  @DisplayName("T24: PlantUML-Ausgabe")
  @Test
  void plantUml() throws IOException {
    List<NamedEnvironment> envs = new ArrayList<>();
    for (String f : List.of("milling-machine.json", "enums.json")) {
      envs.add(new NamedEnvironment(f, AasLoader.load(file("t24-plantuml", f))));
    }
    CdModel model = new AasToCdTranslator(AasToCdTranslator.Options.defaults())
        .translate("Machine", envs);
    String puml = PlantUmlPrinter.print(model);
    assertTrue(puml.startsWith("@startuml\n"), puml);
    assertTrue(puml.endsWith("@enduml\n"), puml);
    assertContains(puml, "title Machine");
    assertContains(puml, "class Axis <<collection>> {\n  name : String\n  position : double\n");
    assertContains(puml, "class Operation <<submodel>> {");
    assertContains(puml, "  startProgram(program : String) : boolean");
    assertContains(puml, "enum Priority {\n  LOW\n");
    assertContains(puml, "Axes *-- \"1..*\" Axis : axes {ordered}");
    assertContains(puml, "Operation \"*\" --> \"1\" Axis : activeAxis");
    assertContains(puml, "Axes \"*\" --> \"*\" Controller : controlledBy / controlledBy");
    // stereotypes with values are omitted
    assertFalse(puml.contains("semanticId"), puml);

    Path out = Files.createDirectories(Path.of("target", "t24-plantuml"));
    Path cdFile = out.resolve("machine.cd");
    Path pumlFile = out.resolve("machine.puml");
    PrintStream originalErr = System.err;
    System.setErr(new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
    try {
      assertEquals(0, Aas2CdCli.run(new String[] {"-o", cdFile.toString(), "--plantuml",
          pumlFile.toString(), file("t24-plantuml", "milling-machine.json").toString()}));
    } finally {
      System.setErr(originalErr);
    }
    assertContains(Files.readString(pumlFile), "class Axis <<collection>> {");
    assertContains(Files.readString(cdFile), "classdiagram MillingMachine {");
  }

  /** T25: one translator instance translates several diagrams independently. */
  @DisplayName("T25: Translator mehrfach verwenden")
  @Test
  void translatorIsReusable() throws IOException {
    String folder = "t25-translator-wiederverwendung";
    List<NamedEnvironment> operations = List.of(new NamedEnvironment("operations.json",
        AasLoader.load(file(folder, "operations.json"))));
    List<NamedEnvironment> machine = List.of(new NamedEnvironment("milling-machine.json",
        AasLoader.load(file(folder, "milling-machine.json"))));
    AasToCdTranslator translator = new AasToCdTranslator(AasToCdTranslator.Options.defaults());

    String first = CdPrinter.print(translator.translate("Operations", operations));
    String other = CdPrinter.print(translator.translate("Machine", machine));
    String again = CdPrinter.print(translator.translate("Operations", operations));

    assertEquals(first, again);
    assertValid(other);
    // nothing of the first run leaks into the second
    assertFalse(other.contains(">> class Control {"), other);
    assertFalse(other.contains("MeasureResult"), other);
    assertContains(other, "boolean startProgram(String program);");
  }

  /**
   * T26: AASX packages whose AAS part is JSON instead of XML yield the same diagram as the JSON
   * file itself (both JSON content types, with and without supplementary files).
   */
  @DisplayName("T26: AASX mit JSON-Teil")
  @ParameterizedTest(name = "T26: {0}")
  @CsvSource({"hsebom-json.aasx, hsebom-1-1-2.json",
      "nameplate-json.aasx, nameplate-3-0-3.json",
      "milling-machine-json.aasx, milling-machine.json"})
  void aasxWithJsonPart(String aasx, String json) throws IOException {
    String fromAasx = translate("t26-aasx-json-teil", aasx);
    String fromJson = translate("t26-aasx-json-teil", json);
    assertValid(fromAasx);
    assertSameDiagram(fromJson, fromAasx);
  }

  /** T26: a JSON part and an XML part of the same template agree; a broken JSON part fails. */
  @DisplayName("T26: AASX mit JSON-Teil - Vergleich mit XML-Teil, defektes Paket")
  @Test
  void aasxJsonPartVersusXmlPart() throws IOException {
    assertSameDiagram(translate("t26-aasx-json-teil", "hsebom-1-1-2.aasx"),
        translate("t26-aasx-json-teil", "hsebom-json.aasx"));
    IOException broken = assertThrows(IOException.class,
        () -> AasLoader.load(file("t26-aasx-json-teil", "abgeschnittener-json-teil.aasx")));
    assertContains(broken.getMessage(), "abgeschnittener-json-teil.aasx: cannot read AASX");
  }

  /** T27: descriptions become documentation comments, display names stereotypes. */
  @DisplayName("T27: description und displayName")
  @Test
  void descriptionAndDisplayName() throws IOException {
    String cd = translate("t27-description-displayname", "description-displayname.json");
    assertValid(cd);
    // description of a class (English preferred over German), display names per language
    assertContains(cd, "  // Machine: A machine tool.\n  <<submodel, displayName=\"Machine\", "
        + "displayName_de=\"Maschine\">> class Machine {");
    // English display name preferred, other languages (incl. regional variants) suffixed
    assertContains(cd, "    // Serial number assigned by the manufacturer.\n    "
        + "<<displayName=\"serial number\", displayName_de=\"Seriennummer\", "
        + "displayName_en_us=\"serial no.\">> Optional<String> serialNumber;");
    // description equal to the definition (up to case and final period): printed once
    assertContains(cd, "    // nominal power\n    <<semanticId=\"urn:example:cd:Power\", "
        + "preferredName=\"Power\">> Optional<Double> power;");
    assertFalse(cd.contains("Nominal power."), cd);
    // description and different definition: both, the definition marked
    assertContains(cd, "    // Torque used for roughing.\n    // Definition: Maximum torque of the "
        + "spindle.\n    <<semanticId=\"urn:example:cd:Torque\", preferredName=\"Torque\">> "
        + "Optional<Double> torque;");
    // only a German display name: it is the preferred one
    assertContains(cd, "    <<displayName=\"Bezeichnung\">> Optional<String> bezeichnung;");
    // merged list items: the first occurrence with documentation wins
    assertContains(cd, "  // Tool: First tool description.\n  <<collection");
    assertContains(cd, "    // Name of the first tool.\n    Optional<String> name;");
    assertFalse(cd.contains("Second tool"), cd);

    // instance without concept descriptions: the descriptions are the only documentation
    String nameplate = translate("t27-description-displayname", "nameplate-4-0-example.json");
    assertValid(nameplate);
    assertContains(nameplate, "    // designation of the entity, company or organization responsible "
        + "for the manufacturing of the product\n    <<semanticId=\"0112//2///61360_7#CBA031#001\", "
        + "displayName=\"manufacturer name\">> MultiLanguageText manufacturerName;");

    // switched off
    String off = translate("Test", new AasToCdTranslator.Options(true, true, true, false),
        "t27-description-displayname", "description-displayname.json");
    assertValid(off);
    assertFalse(off.contains("displayName"), off);
    assertFalse(off.contains("//"), off);
  }

  /** Translates the files of a test folder into one model with default options. */
  private static CdModel model(String testFolder, String name, String... fileNames)
      throws IOException {
    List<NamedEnvironment> envs = new ArrayList<>();
    for (String f : fileNames) {
      envs.add(new NamedEnvironment(f, AasLoader.load(file(testFolder, f))));
    }
    return new AasToCdTranslator(AasToCdTranslator.Options.defaults()).translate(name, envs);
  }

  /** T28: detailed PlantUML shows units, short stereotype values, notes and the legend. */
  @DisplayName("T28: ausführliche PlantUML-Ausgabe")
  @Test
  void plantUmlDetailed() throws IOException {
    CdModel model = model("t28-plantuml-detail", "Demo", "iec61360.json", "enums.json",
        "milling-machine.json");
    String detailed = PlantUmlPrinter.print(model, PlantUmlPrinter.Detail.DETAILED);
    // units in brackets, other short stereotype values in braces
    assertContains(detailed, "  shankDiameter : double [mm] {dataType=REAL_MEASURE} "
        + "{valueFormat=NR2..3.3} {preferredName=shank diameter}\n");
    assertContains(detailed, "  cycleTime : String {valueType=xs:duration}\n");
    // short class stereotypes with value
    assertContains(detailed, "class Controller <<entity>> <<entityType: SelfManagedEntity>> {");
    // documentation of a class as note
    assertContains(detailed, "note top of Tool\n  Werkzeug einer Werkzeugmaschine.\nend note");
    // original values of enum constants; the mapping comments are not repeated in the note
    assertContains(detailed, "  VERY_HIGH (Very high)\n");
    assertContains(detailed, "note top of Priority\n  values of Priority (IEC 61360 value list)"
        + "\nend note");
    assertFalse(detailed.contains("VERY_HIGH = "), detailed);
    // translation notes as legend
    assertContains(detailed, "legend bottom left\n  Translation notes:\n  - Shell Spindle: "
        + "referenced submodel urn:example:sm:missing is not part of the input\nend legend");
    // identifiers stay hidden
    assertFalse(detailed.contains("semanticId"), detailed);
    assertFalse(detailed.contains("unitId"), detailed);

    String compact = PlantUmlPrinter.print(model, PlantUmlPrinter.Detail.COMPACT);
    assertEquals(compact, PlantUmlPrinter.print(model));
    assertContains(compact, "  shankDiameter : double\n");
    assertContains(compact, "class Controller <<entity>> {");
    assertFalse(compact.contains("note top of"), compact);
    assertFalse(compact.contains("legend"), compact);
  }

  /** T29: SVG rendering, directly and via the command line. */
  @DisplayName("T29: SVG-Ausgabe")
  @Test
  void svg() throws IOException {
    CdModel model = model("t29-svg", "Machine", "milling-machine.json");
    String svg = SvgRenderer.render(PlantUmlPrinter.print(model));
    assertTrue(svg.startsWith("<svg") || svg.startsWith("<?xml"), svg.substring(0, 80));
    assertContains(svg, "</svg>");
    assertContains(svg, ">Axis<");
    assertContains(svg, ">startProgram(program : String) : boolean<");

    Path out = Files.createDirectories(Path.of("target", "t29-svg"));
    Path svgFile = out.resolve("machine.svg");
    Files.deleteIfExists(svgFile);
    PrintStream originalErr = System.err;
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
    try {
      assertEquals(0, Aas2CdCli.run("-o", out.resolve("machine.cd").toString(), "--svg",
          svgFile.toString(), "--plantuml-detail",
          file("t29-svg", "milling-machine.json").toString()));
    } finally {
      System.setErr(originalErr);
    }
    String fromCli = Files.readString(svgFile);
    assertContains(fromCli, "</svg>");
    assertContains(fromCli, "Translation notes:");
    assertContains(err.toString(StandardCharsets.UTF_8), "Wrote " + svgFile + " (SVG)");
  }

  /**
   * T40: PDF output of class and object diagram via the command line ({@code --pdf},
   * {@code --od-pdf}), compact and detailed: a PDF document with the class and object names as
   * text, the same bytes on a second run, nothing for {@code --od-pdf} with {@code --no-od}.
   */
  @DisplayName("T40: PDF-Ausgabe")
  @Test
  void pdf() throws IOException {
    String machine = file("t40-pdf", "milling-machine.json").toString();
    Path out = Files.createDirectories(Path.of("target", "t40-pdf"));
    for (String detail : List.of("compact", "detailed")) {
      for (int run = 1; run <= 2; run++) {
        List<String> args = new ArrayList<>(List.of("-o", out.resolve("m.cd").toString(),
            "--pdf", out.resolve(detail + run + ".pdf").toString(),
            "--od-pdf", out.resolve(detail + run + "-od.pdf").toString()));
        if ("detailed".equals(detail)) {
          args.add("--plantuml-detail");
        }
        args.add(machine);
        String messages = runCli(args.toArray(String[]::new));
        assertContains(messages, "(PDF)");
        assertContains(messages, "(object diagram as PDF)");
      }
      byte[] cd = Files.readAllBytes(out.resolve(detail + "1.pdf"));
      byte[] od = Files.readAllBytes(out.resolve(detail + "1-od.pdf"));
      String cdText = new String(cd, StandardCharsets.ISO_8859_1);
      String odText = new String(od, StandardCharsets.ISO_8859_1);
      assertTrue(cdText.startsWith("%PDF-"), detail);
      assertTrue(odText.startsWith("%PDF-"), detail);
      // names are text of the PDF, not paths
      assertContains(cdText, "(MillingMachine)");
      assertContains(cdText, "(Axis)");
      assertContains(odText, "(millingMachine : MillingMachine)");
      // deterministic: a second run gives the same bytes
      assertArrayEquals(cd, Files.readAllBytes(out.resolve(detail + "2.pdf")), detail);
      assertArrayEquals(od, Files.readAllBytes(out.resolve(detail + "2-od.pdf")), detail);
    }
    // the detailed diagram is a different one (translation notes as legend)
    assertFalse(Arrays.equals(Files.readAllBytes(out.resolve("compact1.pdf")),
        Files.readAllBytes(out.resolve("detailed1.pdf"))));

    Path suppressed = out.resolve("no-od.pdf");
    Files.deleteIfExists(suppressed);
    runCli("--no-od", "-o", out.resolve("m.cd").toString(), "--od-pdf", suppressed.toString(),
        machine);
    assertFalse(Files.exists(suppressed), "--no-od suppresses --od-pdf");
  }

  /**
   * T41: the UML style ({@code --plantuml-style uml}) for class and object diagram via the
   * command line: PlantUML in CD4Code notation without class icons and empty compartments; SVG
   * and PDF from the same text, with the names as text.
   */
  @DisplayName("T41: Stil UML")
  @Test
  void umlStyle() throws IOException {
    String machine = file("t41-stil-uml", "milling-machine.json").toString();
    Path out = Files.createDirectories(Path.of("target", "t41-stil-uml"));
    runCli("--plantuml-style", "uml", "-o", out.resolve("m.cd").toString(),
        "--plantuml", out.resolve("m.puml").toString(), "--svg", out.resolve("m.svg").toString(),
        "--pdf", out.resolve("m.pdf").toString(),
        "--od-plantuml", out.resolve("m-od.puml").toString(),
        "--od-svg", out.resolve("m-od.svg").toString(), machine);
    String cd = Files.readString(out.resolve("m.puml"));
    assertContains(cd, "hide circle\n<style>\nclassDiagram {\n");
    assertContains(cd, "class Axis {\n  String name;\n  double position;\n"
        + "  Optional<Double> travelMin;\n");
    assertContains(cd, "  boolean startProgram(String program);\n");
    assertContains(cd, "Axes *-- \"axes {ordered}\\n1..*\" Axis\n");
    assertContains(cd, "Operation \"*\" --> \"activeAxis\\n1\" Axis\n");
    assertFalse(cd.contains("<<submodel>>"), cd);
    String od = Files.readString(out.resolve("m-od.puml"));
    assertContains(od, "hide circle\nhide empty members\n<style>\nobjectDiagram {\n");
    assertContains(od, "  position = 12.5;\n");
    String svg = Files.readString(out.resolve("m.svg"));
    assertContains(svg, ">Optional&lt;Double> travelMin;<");
    assertContains(Files.readString(out.resolve("m-od.svg")), "position = 12.5;");
    assertContains(new String(Files.readAllBytes(out.resolve("m.pdf")),
        StandardCharsets.ISO_8859_1), "(String name;)");
  }

  /**
   * T45: zip-bomb limits for AASX packages. A package whose extra part compresses to 0.0086 of
   * its size (as images in IDTA examples do) is read; Apache POI's default limit of 0.01 rejected
   * it. A part of zeros (0.00097) is still rejected as zip bomb. Loading sets the limits of POI.
   */
  @DisplayName("T45: AASX mit hoher Kompression und Zip-Bombe")
  @Test
  void aasxCompressionLimits() throws IOException {
    String folder = "t45-aasx-kompression";
    String cd = translate(folder, "kompression-hoch.aasx");
    assertValid(cd);
    // the extra part is no AAS content: same diagram as the original package
    assertEquals(normalForm(translate("t12-aasx-templates", "contact-1-0-4.aasx")),
        normalForm(cd));
    IOException bomb = assertThrows(IOException.class,
        () -> AasLoader.load(file(folder, "zip-bombe.aasx")));
    assertContains(bomb.getMessage(), "zip-bombe.aasx: cannot read AASX: Zip bomb detected!");
    assertEquals(AasLoader.MIN_INFLATE_RATIO, ZipSecureFile.getMinInflateRatio());
    assertEquals(AasLoader.MAX_ENTRY_SIZE, ZipSecureFile.getMaxEntrySize());
  }

  /**
   * T44: metamodel V3.1. The same environment as JSON, as XML with the 3/1 namespace and as AASX
   * yields the same class and object diagram: assetKind {@code Role}, entities without
   * {@code entityType}, a file without {@code contentType}, list items named by their idShort, a
   * relationship without ends and the default {@code orderRelevant = true}. A V3.0 document with
   * the 3/1 namespace yields the V3.0 diagram.
   */
  @DisplayName("T44: Metamodell V3.1")
  @Test
  void metamodelV31() throws IOException {
    String folder = "t44-metamodell-v31";
    AasToCdTranslator.Translation json = translation(folder, "Robot", "robot-v31.json");
    String cd = CdPrinter.print(json.classDiagram());
    assertValid(cd);
    assertContains(cd, "<<aas, assetKind=\"Role\">> class RobotArm {");
    // no entityType: no stereotype; globalAssetId only where the entity states one
    assertContains(cd, "  <<entity>> class Gripper {\n    double force;\n  }");
    assertContains(cd, "  <<entity>> class Base {\n    String globalAssetId;\n    double height;\n  }");
    assertContains(cd, "    <<file>> String manual;\n");
    // orderRelevant missing: ordered (the default); false: unordered
    assertContains(cd, "composition RobotData -> (axes) Axis [1..*] {ordered};");
    assertContains(cd, "composition RobotData -> (tools) Tool [1..*];");
    assertContains(cd, "// RobotData: relationship Mounted: (empty) -> (empty) "
        + "(first and second not stated)");
    assertTrue(json.classDiagram().warnings.contains("RobotData.Mounted: relationship without "
        + "first and second (optional since metamodel V3.1), kept as comment"),
        () -> json.classDiagram().warnings.toString());

    String od = validObjectDiagram(json);
    // list items with idShort are named after it; the one without keeps the list name
    assertContains(od, "  axis1:Axis {\n    angle = 90;\n  };");
    assertContains(od, "  axis2:Axis {\n    angle = 45;\n  };");
    assertContains(od, "  axis:Axis {\n    angle = 0;\n  };");
    assertContains(od, "composition robotData -> (axes) axis1;");
    assertContains(od, "  base:Base {\n    globalAssetId = \"urn:t44:asset:base\";");

    for (String other : List.of("robot-v31.xml", "robot-v31.aasx")) {
      AasToCdTranslator.Translation t = translation(folder, "Robot", other);
      assertSameDiagram(cd, CdPrinter.print(t.classDiagram()));
      String otherOd = OdPrinter.print(t.objectDiagram().orElseThrow(), t.classDiagram().sources);
      // equal up to the header comment, which names the input file
      assertEquals(od.substring(od.indexOf("package")),
          otherOd.substring(otherOd.indexOf("package")), other);
    }

    // a V3.0 document read with the 3/1 namespace
    assertSameDiagram(translate("t11-xml-nameplate", "nameplate-3-0-3.xml"),
        translate(folder, "nameplate-3-0-3-ns31.xml"));
  }

  /**
   * T46: input for the metamodel V1.0 or V2.0 is rejected with a clear message and exit code 3,
   * as JSON, XML and AASX, instead of a nearly empty diagram or an unrelated parser error.
   */
  @DisplayName("T46: Metamodell V1.0 und V2.0 werden abgewiesen")
  @Test
  void metamodelV2Rejected() throws IOException {
    String folder = "t46-metamodell-v2";
    String supported = "is not supported; aas2cd reads V3.0 and V3.1 "
        + "(convert the file, e.g. with the AASX Package Explorer)";
    for (String[] c : new String[][] {
        {"machine-v2.json", "V2.0 or older"}, {"machine-v2.xml", "V2.0"},
        {"machine-v1.xml", "V1.0"}, {"machine-v2.aasx", "V2.0"}}) {
      IOException e = assertThrows(IOException.class, () -> AasLoader.load(file(folder, c[0])));
      assertEquals(c[0] + ": metamodel " + c[1] + " " + supported, e.getMessage());
    }
    PrintStream originalErr = System.err;
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
    try {
      assertEquals(Aas2CdCli.INPUT_ERROR,
          Aas2CdCli.run(file(folder, "machine-v2.json").toString()));
    } finally {
      System.setErr(originalErr);
    }
    assertContains(err.toString(StandardCharsets.UTF_8),
        "error: machine-v2.json: metamodel V2.0 or older " + supported);
  }

  /**
   * T47: corrections found when aligning the handbook with the implementation. A relationship
   * whose role is numbered (the name is taken by an attribute) still gets its link; merged
   * entities with different entity types keep the first one instead of two stereotypes; an
   * empty collection or list translated before a filled one leaves no "members unknown"
   * comment or note behind; the items of a list of ranges fill the lists {@code …Min} and
   * {@code …Max} in the object diagram instead of being omitted.
   */
  @DisplayName("T47: Korrekturen beim Zusammenführen und im Objektdiagramm")
  @Test
  void mergeAndObjectDiagramCorrections() throws IOException {
    String folder = "t47-korrekturen-zusammenfuehren";

    AasToCdTranslator.Translation role = translation(folder, "Role", "nummerierte-rolle.json");
    assertContains(CdPrinter.print(role.classDiagram()),
        "  association feeds [*] StationA -> (feeds2) LineB [*];");
    String roleOd = validObjectDiagram(role);
    assertContains(roleOd, "  link stationA -> (feeds2) lineB;");
    assertTrue(role.objectDiagram().orElseThrow().warnings.isEmpty(),
        () -> role.objectDiagram().orElseThrow().warnings.toString());

    AasToCdTranslator.Translation entities = translation(folder, "Bom", "entity-typen.json");
    String entitiesCd = CdPrinter.print(entities.classDiagram());
    assertValid(entitiesCd);
    assertContains(entitiesCd, "  <<entity, semanticId=\"urn:example:cd:Part\", "
        + "entityType=\"CoManagedEntity\">> class Housing {\n"
        + "    double weight;\n    Optional<String> globalAssetId;\n  }");
    assertTrue(entities.classDiagram().warnings.contains("Housing: Motor is a "
        + "SelfManagedEntity, merged with CoManagedEntity; keeping "
        + "entityType=\"CoManagedEntity\""), () -> entities.classDiagram().warnings.toString());
    validObjectDiagram(entities);

    AasToCdTranslator.Translation empty = translation(folder, "Tools", "leere-collection.json");
    String emptyCd = CdPrinter.print(empty.classDiagram());
    assertValid(emptyCd);
    assertFalse(emptyCd.contains("members unknown"), emptyCd);
    assertContains(emptyCd, "  <<collection, semanticId=\"urn:example:cd:Tool\">> class Spare {\n"
        + "    Optional<Double> diameter;\n  }");
    assertContains(emptyCd, "  <<collection, semanticId=\"urn:example:cd:Insert\">> "
        + "class Insert {\n    String grade;\n  }");
    assertTrue(empty.classDiagram().warnings.isEmpty(),
        () -> empty.classDiagram().warnings.toString());

    AasToCdTranslator.Translation ranges = translation(folder, "Limits", "range-liste.json");
    assertValid(CdPrinter.print(ranges.classDiagram()));
    String rangesOd = validObjectDiagram(ranges);
    assertContains(rangesOd, "  limits:Limits {\n"
        + "    bandsMin = [0, 20];\n    bandsMax = [10, 30];\n"
        + "    partialMin = [1, 2];\n    partialMax = [5];\n  };");
    assertEquals(List.of("limits.partialMax: 1 of 2 ranges without max; "
            + "positions differ from the other bound"),
        ranges.objectDiagram().orElseThrow().warnings);
  }

  /**
   * T48: problems in the input are found with their position: schema violations, constraints
   * of the metamodel (including the key chain of a reference) and values that do not fit their
   * type, as JSON, XML and AASX (without
   * position). Syntax errors become findings with position, too. The command line reports them
   * and translates anyway; {@code --strict} stops with exit code 4, {@code --no-input-check}
   * skips the check.
   */
  @DisplayName("T48: Prüfung der AAS-Eingabe")
  @Test
  void inputCheck() throws IOException {
    String folder = "t48-eingabepruefung";
    List<String> common = List.of(
        "AASd-002|Machine data (idShort)",
        "value-type|Machine data/Speed (value)|value \"abc\" is not a valid xs:int",
        "AASd-022|Machine data/Speed (idShort)",
        "value-type|Machine data/Count (value)|value \"300\" is outside the range of xs:byte",
        "value-type|Machine data/Produced (value)|value \"2023-02-30\" is not a valid xs:date "
            + "(no such day)",
        "cardinality|Machine data/Mode (qualifiers.value)",
        "range-order|Machine data/Travel (min)|min 500 is greater than max 10",
        "AASd-108|Machine data/Limits[1] (modelType)",
        "AASd-128|Machine data/Drive (value.keys.value)|key 3 follows a SubmodelElementList and "
            + "has the value \"Speed\"; it must be the index of the list item (a non-negative "
            + "integer)",
        "unique-id|Copy (id)|id urn:t48:sm is also used by Machine data");

    List<InputFinding> json = check(folder, "fehler.json");
    List<String> jsonExpected = new ArrayList<>(common);
    jsonExpected.addAll(List.of(
        "schema|Machine data/Torque (valueType)|\"xs:dbl\" is not a valid valueType",
        "schema|Machine data/Typo (modelType)|\"Proprety\" is not a valid modelType",
        "empty-list|Machine data/Spare (value)",
        "empty-text|Machine data/Fax (value.text)|empty text for language \"de\"; the "
            + "metamodel requires at least one character or no entry for this language"));
    assertFindings(jsonExpected, json);
    assertEquals("fehler.json:13:11", find(json, "Machine data/Speed (value)").location());
    assertEquals("error: fehler.json:56:11: Machine data/Travel (min): min 500 is greater "
        + "than max 10 [range-order]", find(json, "Machine data/Travel (min)").toString());
    assertEquals(InputFinding.Severity.WARNING,
        find(json, "Machine data/Spare (value)").severity());
    assertEquals(InputFinding.Severity.WARNING,
        find(json, "Machine data/Fax (value.text)").severity());

    List<InputFinding> xml = check(folder, "fehler.xml");
    assertFindings(common, xml);
    assertEquals(9, find(xml, "Machine data/Speed (value)").line());
    assertEquals(16, find(xml, "Machine data/Limits[1] (modelType)").line());
    assertEquals(17, find(xml, "Machine data/Drive (value.keys.value)").line());
    assertEquals(22, find(xml, "Copy (id)").line());

    List<InputFinding> aasx = check(folder, "fehler.aasx");
    assertFindings(common, aasx);
    assertTrue(aasx.stream().allMatch(f -> f.line() == 0), aasx::toString);
    assertEquals("/submodels/0/submodelElements/0/value",
        find(aasx, "Machine data/Speed (value)").pointer());

    for (String[] c : new String[][] {{"syntax.json", "syntax.json:3:22"},
        {"syntax.xml", "syntax.xml:5:13"}}) {
      IOException e = assertThrows(IOException.class, () -> AasLoader.load(file(folder, c[0])));
      InputFinding f = InputChecker.ofLoadError(c[0], e).orElseThrow();
      assertEquals(c[1], f.location());
      assertEquals("syntax", f.rule());
    }

    String err = runCli("--no-od", "--no-validate", file(folder, "fehler.json").toString());
    assertContains(err, "error: fehler.json:13:11: Machine data/Speed (value): value \"abc\" is "
        + "not a valid xs:int [value-type]");
    assertFalse(runCli("--no-od", "--no-validate", "--no-input-check",
        file(folder, "fehler.json").toString()).contains("[value-type]"));
    PrintStream originalErr = System.err;
    PrintStream originalOut = System.out;
    ByteArrayOutputStream strict = new ByteArrayOutputStream();
    System.setErr(new PrintStream(strict, true, StandardCharsets.UTF_8));
    System.setOut(new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
    try {
      assertEquals(Aas2CdCli.INPUT_INVALID,
          Aas2CdCli.run("--strict", "--no-od", file(folder, "fehler.json").toString()));
      assertEquals(Aas2CdCli.INPUT_ERROR,
          Aas2CdCli.run("--no-od", file(folder, "syntax.json").toString()));
    } finally {
      System.setErr(originalErr);
      System.setOut(originalOut);
    }
    assertContains(strict.toString(StandardCharsets.UTF_8),
        "The input violates the AAS metamodel (see above); nothing written.");
    assertContains(strict.toString(StandardCharsets.UTF_8),
        "error: syntax.json:3:22: cannot read JSON: Unexpected character");
  }

  /**
   * T49: a list of collections is {@code [1..*]} if it is mandatory and has items, also when
   * its items carry no cardinality qualifier of their own; a list that may be empty, an item
   * whose qualifier allows zero, and a list without items give {@code [*]}.
   */
  @DisplayName("T49: Multiplizität von Listen")
  @Test
  void listMultiplicity() throws IOException {
    String cd = translate("t49-listen-multiplizitaet", "listen.json");
    assertContains(cd, "composition Storage -> (boxes) Box [1..*] {ordered};");
    assertContains(cd, "composition Storage -> (pallets) Pallet [1..*] {ordered};");
    assertContains(cd, "composition Storage -> (crates) Crate [*] {ordered};");
    assertContains(cd, "composition Storage -> (bins) Bin [*] {ordered};");
    assertContains(cd, "composition Storage -> (trays) Tray [*] {ordered};");
  }

  /** Checks an input file of a test folder. */
  private static List<InputFinding> check(String folder, String fileName) throws IOException {
    byte[] content = Files.readAllBytes(file(folder, fileName));
    return InputChecker.check(fileName, content, AasLoader.load(fileName, content));
  }

  /** The finding about an element path. */
  private static InputFinding find(List<InputFinding> findings, String element) {
    return findings.stream().filter(f -> f.element().equals(element)).findFirst()
        .orElseThrow(() -> new AssertionError("no finding for " + element + ": " + findings));
  }

  /**
   * Asserts the findings, in any order: each expectation is {@code rule|element} or
   * {@code rule|element|message}.
   */
  private static void assertFindings(List<String> expected, List<InputFinding> findings) {
    TreeSet<String> actual = new TreeSet<>();
    TreeSet<String> wanted = new TreeSet<>();
    for (String e : expected) {
      String[] p = e.split("\\|");
      wanted.add(e);
      InputFinding f = find(findings, p[1]);
      actual.add(p.length > 2 ? f.rule() + "|" + f.element() + "|" + f.message()
          : f.rule() + "|" + f.element());
    }
    assertEquals(wanted, actual);
    assertEquals(expected.size(), findings.size(), findings::toString);
  }

  /** Runs the command line, expects exit code 0 and returns what it wrote to stderr. */
  private static String runCli(String... args) throws IOException {
    PrintStream originalErr = System.err;
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
    try {
      assertEquals(0, Aas2CdCli.run(args), () -> err.toString(StandardCharsets.UTF_8));
    } finally {
      System.setErr(originalErr);
    }
    return err.toString(StandardCharsets.UTF_8);
  }

  /** Entries of the normal form that belong to the given class declarations. */
  private static TreeSet<String> classEntries(String cd, String... classNames) {
    TreeSet<String> result = new TreeSet<>();
    for (String entry : normalForm(cd)) {
      for (String name : classNames) {
        if (entry.contains(" class " + name + " {")) {
          result.add(entry);
        }
      }
    }
    return result;
  }

  /** T30: templates define the type; instances are checked against them, not merged. */
  @DisplayName("T30: Template vs. Instanz")
  @Test
  void templateVersusInstance() throws IOException {
    String folder = "t30-template-instanz";
    String template = translate(folder, "nameplate-4-0-template.json");
    String withExample = translate(folder, "nameplate-4-0-template.json",
        "nameplate-4-0-example.json");
    String withVariant = translate(folder, "nameplate-4-0-template.json",
        "nameplate-4-0-instance-variant.json");
    assertValid(withVariant);

    // the instances do not change the classes of the template
    String[] types = {"Nameplate", "AddressInformation", "Marking"};
    assertEquals(3, classEntries(template, types).size(), template);
    assertEquals(classEntries(template, types), classEntries(withExample, types));
    assertEquals(classEntries(template, types), classEntries(withVariant, types));
    assertContains(withVariant, "MultiLanguageText manufacturerName;");
    assertFalse(withVariant.contains("ratedVoltage"), withVariant);

    // the IDTA example conforms to the template
    assertFalse(withExample.contains("Instance https://"), withExample);

    // deviations of the variant are reported
    String label = "Instance https://admin-shell.io/idta/SubmodelTemplate/DigitalNameplate/4/0/"
        + "variant: ";
    assertContains(withVariant, label + "ManufacturerName is missing (cardinality 1)");
    assertContains(withVariant, label + "AddressInformation/PostalCode is missing (cardinality 1)");
    assertContains(withVariant, label + "Markings[0]/MarkingFile is missing (cardinality 1)");
    assertContains(withVariant, label + "RatedVoltage is not part of the template");
    assertContains(withVariant, label
        + "SerialNumber is a MultiLanguageProperty, the template has a Property");
    assertContains(withVariant, label + "HardwareVersion occurs 2 times (cardinality 0..1)");
    // renamed element with the template's semanticId is recognized
    assertFalse(withVariant.contains(label + "Origin"), withVariant);
    // the shell of the instance points to the template's class
    assertContains(withVariant,
        "association [*] NameplateVariantAAS -> (nameplate) Nameplate [1];");

    // with mergeInstances, the instance changes the class as before
    String merged = translate("Test", new AasToCdTranslator.Options(true, true, true, true, true),
        folder, "nameplate-4-0-template.json", "nameplate-4-0-instance-variant.json");
    assertValid(merged);
    assertContains(merged, "Optional<MultiLanguageText> manufacturerName;");
    assertContains(merged, "Optional<Double> ratedVoltage;");
    assertContains(merged, "Optional<String> origin;");

    Path out = Files.createDirectories(Path.of("target", folder));
    PrintStream originalErr = System.err;
    System.setErr(new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
    try {
      assertEquals(0, Aas2CdCli.run("--merge-instances", "-o", out.resolve("merged.cd").toString(),
          file(folder, "nameplate-4-0-template.json").toString(),
          file(folder, "nameplate-4-0-instance-variant.json").toString()));
    } finally {
      System.setErr(originalErr);
    }
    assertContains(Files.readString(out.resolve("merged.cd")), "Optional<Double> ratedVoltage;");
  }

  /** Translates the files of a test folder into class diagram and optional object diagram. */
  private static AasToCdTranslator.Translation translation(String testFolder, String name,
      String... fileNames) throws IOException {
    List<NamedEnvironment> envs = new ArrayList<>();
    for (String f : fileNames) {
      envs.add(new NamedEnvironment(f, AasLoader.load(file(testFolder, f))));
    }
    return new AasToCdTranslator(AasToCdTranslator.Options.defaults()).translateAll(name, envs);
  }

  /**
   * Prints the object diagram of a translation, stores the class diagram's symbols in the
   * build directory and asserts that MontiCore accepts the object diagram.
   */
  private static String validObjectDiagram(AasToCdTranslator.Translation t) throws IOException {
    OdModel od = t.objectDiagram().orElseThrow();
    String text = OdPrinter.print(od, t.classDiagram().sources);
    Path folder = Files.createDirectories(Path.of("target", "t31-objektdiagramm",
        t.classDiagram().name));
    assertTrue(CdValidator.validateAndStoreSymbols(CdPrinter.print(t.classDiagram()),
        folder.resolve(t.classDiagram().name + ".cdsym")).isValid());
    OdValidator.Result result = OdValidator.validate(text, folder);
    assertTrue(result.isValid(), () -> "invalid OD4Development:\n" + result.findings() + "\n"
        + text);
    return text;
  }

  /** T31: object diagram with the instance values, valid for MontiCore and checked by aas2cd. */
  @DisplayName("T31: Objektdiagramm der Instanzwerte")
  @Test
  void objectDiagram() throws IOException {
    String folder = "t31-objektdiagramm";
    // instance model: objects, values, compositions, references, relationships, shell
    AasToCdTranslator.Translation machine = translation(folder, "Machine", "milling-machine.json");
    String od = validObjectDiagram(machine);
    assertContains(od, "package instances;\n\nimport Machine.*;\n\nobjectdiagram MachineInstances {");
    assertContains(od, "  axis:Axis {\n    name = \"X\";\n    position = 12.5;\n"
        + "    travelMin = 0;\n    travelMax = 600;\n  };");
    assertContains(od, "  axis2:Axis {\n    name = \"Y\";\n    position = 3.0;\n    homed = true;");
    assertContains(od, "    state = :MultiLanguageText {\n      texts = [\"en\" -> \"running\", "
        + "\"de\" -> \"läuft\"];\n    };");
    assertContains(od, "    globalAssetId = \"urn:example:asset:twincat-ipc\";");
    assertContains(od, "    manual = \"https://example.org/manual.pdf\";");
    assertContains(od, "  composition axes -> (axes) axis;\n  composition axes -> (axes) axis2;");
    assertContains(od, "  link millingMachine -> (axes) axes;");
    assertContains(od, "  link operation -> (activeAxis) axis;");
    assertContains(od, "  link axes -> (controlledBy) controller;");
    // the empty blob configuration is optional: no note about a missing mandatory value
    assertFalse(od.contains("mandatory attribute configuration"), od);

    // value notation by type: enums, booleans, numbers, lists, blobs, ranges, escaping
    String service = validObjectDiagram(translation(folder, "Service", "service-instance.json"));
    assertContains(service, "    priority = Priority.VERY_HIGH;");
    assertContains(service, "    mode = Mode.MANUAL;");
    assertContains(service, "    enabled = true;");
    assertContains(service, "    weight = 25;");
    assertContains(service, "    note = \"Say \\\"hello\\\"\";");
    assertContains(service, "    tags = [\"urgent\", \"remote\"];");
    assertContains(service, "    attachment = ...;");
    assertContains(service, "    windowMin = 8;\n    windowMax = 17;");
    assertContains(service, "  link service -> (serviceRequest) serviceRequest;");
    assertContains(service, "serviceRequest.quantity: value \"abc\" does not fit type int; "
        + "kept as string");
    assertContains(service, "serviceRequest.code: value \"unknown\" does not fit type Code; "
        + "kept as string");

    // instance of a template: renamed element by semanticId, deviations reported
    String nameplate = validObjectDiagram(translation(folder, "Nameplate",
        "nameplate-4-0-template.json", "nameplate-4-0-instance-variant.json"));
    assertContains(nameplate, "    countryOfOrigin = \"DE\";");
    assertFalse(nameplate.contains("ratedVoltage ="), nameplate);
    assertContains(nameplate, "nameplate.ratedVoltage: class Nameplate has no such attribute; "
        + "value omitted");
    assertContains(nameplate, "nameplate.serialNumber: a multi-language value does not fit type "
        + "String; value omitted");
    assertContains(nameplate, "nameplate.hardwareVersion: more than one value; only the first "
        + "is kept");
    assertContains(nameplate, "nameplate: mandatory attribute manufacturerName has no value");
    // only the shell of the instance becomes an object
    assertEquals(1, nameplate.split(":DigitalNameplateAAS \\{", -1).length - 1
        + nameplate.split(":NameplateVariantAAS \\{", -1).length - 1, nameplate);

    // a template alone has no instance values
    assertTrue(translation(folder, "Nameplate", "nameplate-4-0-template.json")
        .objectDiagram().isEmpty());
    // MontiCore rejects unknown types (negative test of the validator)
    assertFalse(OdValidator.validate("package p;\nimport Machine.*;\nobjectdiagram X {\n"
        + "  x:UnknownType {};\n}\n", Path.of("target", folder, "Machine")).isValid());
  }

  /**
   * T33: operation values as comment of the owning object, events as objects with their state,
   * and the check of nested list values.
   */
  @DisplayName("T33: Operationen und Events im Objektdiagramm")
  @Test
  void operationsAndEventsInObjectDiagram() throws IOException {
    String folder = "t33-objektdiagramm-operation-event";
    AasToCdTranslator.Translation drill = translation(folder, "Drill", "drill-instance.json");
    String cd = CdPrinter.print(drill.classDiagram());
    assertValid(cd);
    assertContains(cd, "<<inout=\"Counter\">> StartProgramResult startProgram(String program, "
        + "int counter);");
    String od = validObjectDiagram(drill);
    // operation: values of all variables, inoutput on both sides; no comment without values
    assertContains(od, "  drill:Drill {\n"
        + "    // startProgram(program = \"P1\", counter = 3) : accepted = true, counter = 3\n"
        + "    speed = 1200;\n  };");
    assertFalse(od.contains("reset("), od);
    // event: object with its state, enum values as constants, date and duration as text
    assertContains(od, "  speedChanged:SpeedChanged {\n"
        + "    observed = \"urn:example:sm:drill/Speed\";\n"
        + "    direction = EventDirection.OUTPUT;\n    state = EventState.ON;\n"
        + "    messageTopic = \"drill/speed\";\n"
        + "    lastUpdate = \"2026-12-10T08:15:00Z\";\n    minInterval = \"PT1S\";\n  };");
    assertContains(od, "  composition drill -> (speedChanged) speedChanged;");

    // conformance of nested lists: depth and object types (negative tests)
    AasToCdTranslator.Translation lists = translation("t23-listen-von-listen", "Lists",
        "lists-instance.json");
    CdModel model = lists.classDiagram();
    OdModel wrong = new OdModel("Wrong", "instances", model.name);
    OdObject geometry = new OdObject("geometry", model.classByName("Geometry").orElseThrow());
    OdObject notAPoint = new OdObject("p", model.classByName("Geometry").orElseThrow());
    geometry.attributes.add(new OdAttribute("matrix",
        new ListValue(List.of(new Literal("1.0")))));
    geometry.attributes.add(new OdAttribute("polygons",
        new ListValue(List.of(new ListValue(List.of(new ObjectValue(notAPoint)))))));
    geometry.attributes.add(new OdAttribute("cube", new Literal("1")));
    wrong.objects.add(geometry);
    new OdConformance(wrong, model).check();
    assertTrue(wrong.warnings.contains(
        "geometry.matrix: single value for type List<List<Double>>"), wrong.warnings::toString);
    assertTrue(wrong.warnings.contains(
        "geometry.polygons: object of class Geometry for type List<List<Point>>"),
        wrong.warnings::toString);
    assertTrue(wrong.warnings.contains(
        "geometry.cube: single value for type List<List<List<Integer>>>"),
        wrong.warnings::toString);
  }

  /**
   * T34: relationships whose ends are the IDTA placeholder {@code IntentionallyEmpty}: inside an
   * Entity, the ends are derived from the entity tree (first end the owner, second end its only
   * child Entity class, otherwise the owner) and marked {@code <<derivedEnds>>}; outside an
   * Entity, or with an unresolvable non-placeholder end, they stay comments.
   */
  @DisplayName("T34: Relationen mit Platzhalter-Enden")
  @Test
  void placeholderRelationships() throws IOException {
    AasToCdTranslator.Translation t = translation("t34-relationen-platzhalter", "Plant",
        "plant-template.json");
    CdModel model = t.classDiagram();
    String cd = CdPrinter.print(model);
    assertValid(cd);
    // owner with exactly one child Entity class: owner -> child
    assertContains(cd, "<<derivedEnds>> association lineHasPart [*] Line -> (hasPart) "
        + "Station [*];");
    // owner without child Entity: owner -> owner; translated first, so it keeps the plain name
    assertContains(cd, "<<derivedEnds>> association hasPart [*] Station -> (hasPart) "
        + "Station [*];");
    // several child Entity classes: owner -> owner
    assertContains(cd, "<<derivedEnds>> association isPartOf [*] Cell -> (isPartOf) Cell [*];");
    // one placeholder, the other end resolved
    assertContains(cd, "<<derivedEnds>> association uses [*] Hall -> (uses) Line [*];");
    // not inside an Entity / other end unresolvable: comment as before
    assertContains(cd, "// Notes: relationship SameAs: https://admin-shell.io/SMT/General/"
        + "IntentionallyEmpty -> https://admin-shell.io/SMT/General/IntentionallyEmpty");
    assertContains(cd, "// Area: relationship Borders: https://admin-shell.io/SMT/General/"
        + "IntentionallyEmpty -> urn:example:sm:plant/Missing");
    // every derivation is reported
    assertTrue(model.warnings.contains(
        "Line.HasPart: relationship ends are placeholders, derived as Line -> Station"),
        model.warnings::toString);
    assertTrue(model.warnings.contains(
        "Area.Borders: relationship ends not resolvable to classes, kept as comment"),
        model.warnings::toString);
  }

  /**
   * T35: domain information that was ignored so far: IEC 61360 preferred and short name, symbol
   * and level type; supplemental semanticIds; content types of files; valueIds of templates (in
   * the class diagram) and instances (comment in the object diagram); asset type, asset ids and
   * thumbnail of shells; specific asset ids of entities; SMT/AllowedValue alternatives as enum.
   */
  @DisplayName("T35: fachliche Angaben (IEC 61360, valueId, Asset-Informationen, AllowedValue)")
  @Test
  void domainInformation() throws IOException {
    AasToCdTranslator.Translation t = translation("t35-fachliche-angaben", "Pump", "pump.json");
    String cd = CdPrinter.print(t.classDiagram());
    assertValid(cd);
    // IEC 61360 and supplemental semanticIds
    assertContains(cd, "<<semanticId=\"urn:cd:MaxPressure\", supplementalSemanticIds="
        + "\"0173-1#02-AAA123#001, urn:other:Pressure\", unit=\"bar\", dataType=\"REAL_MEASURE\", "
        + "preferredName=\"Maximum pressure\", shortName=\"MaxPressure\", symbol=\"p_max\", "
        + "levelType=\"max\">> double maxPressure;");
    // simple alternatives of SMT/AllowedValue: enum, the pattern stays as stereotype
    assertContains(cd, "<<allowedValue=\"^(good|bad)$\">> Condition condition;");
    assertContains(cd, "// Condition: values of Condition (SMT/AllowedValue)");
    assertContains(cd, "  enum Condition {\n    GOOD, BAD;\n  }");
    // valueId: stereotype only in templates
    assertContains(cd, "  <<submodel>> class MaterialSpec {\n"
        + "    <<valueId=\"0173-1#07-STEEL#001\">> String material;\n  }");
    assertContains(cd, "    String material;\n");
    // content type of a file
    assertContains(cd, "<<file, contentType=\"application/pdf\">> String manual;");
    // specific asset ids of a self-managed entity
    assertContains(cd, "class Motor {\n    String globalAssetId;\n"
        + "    Map<String, String> specificAssetIds;\n  }");
    // asset information of the shell
    assertContains(cd, "<<aas, assetKind=\"Instance\", assetType=\"urn:type:pump\">> class PumpAAS "
        + "{\n    String globalAssetId;\n    Map<String, String> specificAssetIds;\n"
        + "    <<file, contentType=\"image/png\">> String defaultThumbnail;\n  }");

    String od = validObjectDiagram(t);
    assertContains(od, "  pump:Pump {\n    // valueId of material: 0173-1#07-STEEL#001\n"
        + "    maxPressure = 10.5;\n    condition = Condition.GOOD;\n    material = \"steel\";\n");
    assertContains(od, "  motor:Motor {\n    globalAssetId = \"urn:asset:motor\";\n"
        + "    specificAssetIds = [\"serialNumber\" -> \"M-42\"];\n  };");
    assertContains(od, "  pumpAAS:PumpAAS {\n    globalAssetId = \"urn:asset:pump\";\n"
        + "    specificAssetIds = [\"serialNumber\" -> \"P-1\", \"manufacturerId\" -> \"ACME\"];\n"
        + "    defaultThumbnail = \"/aasx/pump.png\";\n  };");
  }

  /**
   * T37: idShorts that start with a digit or an underscore become valid CD4Code names: types
   * start with an upper-case letter ({@code 221-412} becomes {@code N221_412}), members with a
   * lower-case letter ({@code n221_412}, {@code n3DModelAvailable}); leading underscores are
   * dropped. Class and object diagram are accepted by MontiCore.
   */
  @DisplayName("T37: Namen mit Ziffer oder Unterstrich am Anfang")
  @Test
  void leadingDigit() throws IOException {
    AasToCdTranslator.Translation t = translation("t37-ziffer-am-anfang", "Terminal",
        "terminal.json");
    String cd = CdPrinter.print(t.classDiagram());
    assertValid(cd);
    assertContains(cd, "<<aas, assetKind=\"Type\">> class N221_412 {");
    assertContains(cd, "association [*] N221_412 -> (technicalData) TechnicalData [1];");
    assertContains(cd, "    boolean n3DModelAvailable;\n");
    assertContains(cd, "    String internalCode;\n");
    assertFalse(cd.contains(" _"), "no identifier starts with an underscore");

    String od = validObjectDiagram(t);
    assertContains(od, "  n221_412:N221_412 {\n");
    assertContains(od, "  link n221_412 -> (technicalData) technicalData;");
    assertContains(od, "    n3DModelAvailable = true;\n    internalCode = \"X-7\";\n");
  }

  /**
   * T38: in an instance that defines its type itself (no template), an element without value
   * and without cardinality qualifier is optional; one with value stays mandatory, as does an
   * empty element with {@code SMT/Cardinality = One}, an empty element of a template and an
   * empty element of an instance that is checked against its template. A member that is empty in
   * one merged occurrence and filled in another is optional. Empty strings are no values in the
   * object diagram either.
   */
  @DisplayName("T38: leere Instanzwerte ohne Kardinalitäts-Qualifier sind optional")
  @Test
  void emptyInstanceValues() throws IOException {
    String folder = "t38-leere-instanzwerte";
    AasToCdTranslator.Translation t = translation(folder, "Device", "instance.json");
    String cd = CdPrinter.print(t.classDiagram());
    assertValid(cd);
    assertContains(cd, "  <<submodel, semanticId=\"urn:t38:Device\">> class Device {\n"
        + "    Optional<String> emptyProperty;\n"
        + "    Optional<String> blankProperty;\n"
        + "    String filledProperty;\n"
        + "    <<file, contentType=\"application/pdf\">> Optional<String> emptyFile;\n"
        + "    <<file, contentType=\"application/pdf\">> String filledFile;\n"
        + "    <<blob, contentType=\"application/xml\">> Optional<String> emptyBlob;\n"
        + "    <<blob, contentType=\"application/xml\">> String filledBlob;\n"
        + "    Optional<MultiLanguageText> emptyText;\n"
        + "    MultiLanguageText filledText;\n"
        + "    Optional<Double> emptyRangeMin;\n"
        + "    Optional<Double> emptyRangeMax;\n"
        + "    Optional<Double> filledRangeMin;\n"
        + "    Optional<Double> filledRangeMax;\n"
        + "    String requiredSerial;\n"
        + "    <<reference>> Optional<String> emptyReference;\n"
        + "    <<reference>> String filledReference;\n  }");
    // collections are structure: an empty one stays a mandatory composition
    assertContains(cd, "composition Device -> (housing) Housing [1];");
    // list items are merged occurrences: label is empty in one item
    assertContains(cd, "class Part {\n    Optional<String> label;\n    String code;\n  }");
    String od = validObjectDiagram(t);
    assertFalse(od.contains("blankProperty"), od);
    assertContains(od, "    filledProperty = \"pump\";\n");
    // the only note: the empty element with SMT/Cardinality = One
    assertEquals(List.of(" *   - device: mandatory attribute requiredSerial has no value"),
        od.lines().filter(l -> l.startsWith(" *   - ")).toList());

    // same submodel in two files: emptyProperty has a value only in the second
    String merged = CdPrinter.print(
        translation(folder, "Device", "instance.json", "instance-2.json").classDiagram());
    assertContains(merged, "    Optional<String> emptyProperty;\n");
    assertContains(merged, "    String filledProperty;\n");

    // a template: empty elements stay mandatory
    String template = CdPrinter.print(translation(folder, "Rating", "template.json")
        .classDiagram());
    assertContains(template, "class Rating {\n    double maxPressure;\n    String unit;\n  }");

    // an instance checked against its template: the template defines the type
    AasToCdTranslator.Translation checked =
        translation(folder, "Rating", "template.json", "rating-instance.json");
    assertContains(CdPrinter.print(checked.classDiagram()),
        "class Rating {\n    double maxPressure;\n    String unit;\n  }");
    assertContains(validObjectDiagram(checked), "rating: mandatory attribute unit has no value");
  }

  /**
   * T42: lists of ReferenceElements and RelationshipElements in the object diagram. Items that
   * resolve to objects become links of the association to their class, the others values of the
   * {@code <<reference>> List<String>} attribute, even if the class diagram numbers it; an item
   * without value is skipped. Before, all items were omitted with a note.
   */
  @DisplayName("T42: Referenzlisten im Objektdiagramm")
  @Test
  void referenceListsInObjectDiagram() throws IOException {
    AasToCdTranslator.Translation t =
        translation("t42-od-referenzlisten", "Documentation", "documentation.json");
    String cd = CdPrinter.print(t.classDiagram());
    assertValid(cd);
    assertContains(cd, "class Documentation {\n    <<reference>> List<String> refersTo2;\n  }");
    assertContains(cd, "association [*] Documentation -> (refersTo) Manual [*];");
    assertContains(cd, "association [*] Documentation -> (refersTo3) Datasheet [*];");
    String od = validObjectDiagram(t);
    assertContains(od, "  documentation:Documentation {\n"
        + "    refersTo2 = [\"https://example.org/iso-4413\"];\n  };");
    assertContains(od, "  link documentation -> (refersTo) manual;\n"
        + "  link documentation -> (refersTo3) datasheet;\n"
        + "  link manual -> (replaces) datasheet;\n");
    assertFalse(od.contains("Notes:"), od);
  }

  /**
   * T43: numbers outside the range of their CD4Code type: {@code xs:unsignedLong} and
   * {@code xs:integer} above {@code long}, {@code xs:int} above {@code int}, overflows of
   * {@code double} and {@code float} and {@code NaN} are kept as strings and reported; the
   * limits themselves fit. Before, too large integers were written silently as {@code long}.
   */
  @DisplayName("T43: Zahlen außerhalb des Zieltyps")
  @Test
  void numbersOutOfRange() throws IOException {
    AasToCdTranslator.Translation t =
        translation("t43-od-zahlenbereiche", "Limits", "limits.json");
    assertValid(CdPrinter.print(t.classDiagram()));
    String od = validObjectDiagram(t);
    assertContains(od, "  limits:Limits {\n"
        + "    count = 42;\n"
        + "    intOverflow = \"2147483648\";\n"
        + "    longMax = 9223372036854775807;\n"
        + "    unsignedMax = \"18446744073709551615\";\n"
        + "    hugeInteger = \"" + "1234567890".repeat(7) + "\";\n"
        + "    ratio = 150;\n"
        + "    doubleOverflow = \"1e400\";\n"
        + "    floatOverflow = \"1e39\";\n"
        + "    notANumber = \"NaN\";\n  };");
    assertEquals(List.of("intOverflow", "unsignedMax", "hugeInteger", "doubleOverflow",
            "floatOverflow", "notANumber"),
        od.lines().filter(l -> l.startsWith(" *   - limits."))
            .map(l -> l.substring(" *   - limits.".length(), l.indexOf(':'))).toList());
  }

  /**
   * T39: result classes of operations are translated after all submodels; whether their
   * attributes state a valueId depends on the operation's own submodel (only templates state
   * one), not on the submodel translated last.
   */
  @DisplayName("T39: valueId in Ergebnisklassen von Operationen")
  @Test
  void operationValueIds() throws IOException {
    String folder = "t39-operationen-valueid";
    String templateFirst = CdPrinter.print(
        translation(folder, "Tooling", "template-first.json").classDiagram());
    assertValid(templateFirst);
    assertContains(templateFirst, "  <<operationResult>> class InspectResult {\n"
        + "    <<valueId=\"0173-1#07-STEEL#001\">> String material;\n    boolean ok;\n  }");
    String instanceFirst = CdPrinter.print(
        translation(folder, "Station", "instance-first.json").classDiagram());
    assertValid(instanceFirst);
    assertContains(instanceFirst, "  <<operationResult>> class ProbeResult {\n"
        + "    String material;\n    boolean ok;\n  }");
    assertFalse(instanceFirst.contains("valueId"), instanceFirst);
  }

  /**
   * T36: the object diagram as PlantUML and SVG ({@code --od-plantuml}, {@code --od-svg}),
   * compact and detailed; without instance values only a note.
   */
  @DisplayName("T36: Objektdiagramm als PlantUML und SVG")
  @Test
  void objectDiagramGraphics() throws IOException {
    String folder = "t36-objektdiagramm-grafik";
    String pump = file(folder, "pump.json").toString();
    String template = file(folder, "template.json").toString();
    Path out = Files.createDirectories(Path.of("target", folder));
    for (String f : List.of("Pump.puml", "Pump.svg", "Detail.puml", "None.puml")) {
      Files.deleteIfExists(out.resolve(f));
    }
    PrintStream originalErr = System.err;
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
    try {
      assertEquals(0, Aas2CdCli.run("-o", out.resolve("Pump.cd").toString(), "--od-plantuml",
          out.resolve("Pump.puml").toString(), "--od-svg", out.resolve("Pump.svg").toString(),
          pump));
      assertEquals(0, Aas2CdCli.run("-o", out.resolve("Pump.cd").toString(), "--plantuml-detail",
          "--od-plantuml", out.resolve("Detail.puml").toString(), pump));
      assertEquals(0, Aas2CdCli.run("-o", out.resolve("None.cd").toString(), "--od-plantuml",
          out.resolve("None.puml").toString(), template));
    } finally {
      System.setErr(originalErr);
    }
    String messages = err.toString(StandardCharsets.UTF_8);
    String compact = Files.readString(out.resolve("Pump.puml"));
    assertContains(compact, "object \"<u>pump : Pump</u>\" as pump {\n  maxPressure = 10.5\n");
    assertContains(compact, "pump *-- motor : motor\npumpAAS --> pump : pump\n");
    assertFalse(compact.contains("note right of"), compact);
    String svg = Files.readString(out.resolve("Pump.svg"));
    for (String text : List.of("pump : Pump", "motor : Motor", "pumpAAS : PumpAAS",
        "maxPressure = 10.5")) {
      assertContains(svg, text);
    }
    String detailed = Files.readString(out.resolve("Detail.puml"));
    assertContains(detailed, "note right of pump\n  valueId of material: 0173-1#07-STEEL#001\n");
    assertContains(messages, "Wrote " + out.resolve("Pump.svg") + " (object diagram as SVG)");
    assertFalse(Files.exists(out.resolve("None.puml")), messages);
    assertContains(messages, "note: no instance values, no object diagram written");
  }

  /** T32: the command line writes the object diagram by default next to the class diagram. */
  @DisplayName("T32: Objektdiagramm auf der Kommandozeile")
  @Test
  void objectDiagramCommandLine() throws IOException {
    String folder = "t32-objektdiagramm-cli";
    String machine = file(folder, "milling-machine.json").toString();
    String template = file(folder, "nameplate-4-0-template.json").toString();
    Path out = Files.createDirectories(Path.of("target", folder));
    for (String f : List.of("Machine.cd", "Machine.od", "MillingMachine.cdsym", "NoOd.cd",
        "NoOd.od", "custom/instances.od", "custom/MillingMachine.cdsym", "Template.cd",
        "Template.od")) {
      Files.deleteIfExists(out.resolve(f));
    }
    PrintStream originalErr = System.err;
    PrintStream originalOut = System.out;
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
    System.setOut(new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
    try {
      // default: instance values -> Name.od and symbols next to -o
      assertEquals(0, Aas2CdCli.run("-o", out.resolve("Machine.cd").toString(), machine));
      // --no-od
      assertEquals(0, Aas2CdCli.run("--no-od", "-o", out.resolve("NoOd.cd").toString(), machine));
      // explicit --od
      assertEquals(0, Aas2CdCli.run("-o", out.resolve("NoOd.cd").toString(), "--no-validate",
          "--od", out.resolve("custom/instances.od").toString(), "--no-od", machine));
      assertEquals(0, Aas2CdCli.run("--od", out.resolve("custom/instances.od").toString(),
          machine));
      // class diagram on stdout: no place for the object diagram
      assertEquals(0, Aas2CdCli.run(machine));
      // no instance values
      assertEquals(0, Aas2CdCli.run("-o", out.resolve("Template.cd").toString(), "--od",
          out.resolve("Template.od").toString(), template));
    } finally {
      System.setErr(originalErr);
      System.setOut(originalOut);
    }
    String messages = err.toString(StandardCharsets.UTF_8);
    assertTrue(Files.exists(out.resolve("Machine.od")), messages);
    assertTrue(Files.exists(out.resolve("MillingMachine.cdsym")), messages);
    assertContains(Files.readString(out.resolve("Machine.od")), "objectdiagram MillingMachineInstances {");
    assertContains(messages, "Wrote " + out.resolve("Machine.od") + " (6 objects, 7 links)");
    assertFalse(Files.exists(out.resolve("NoOd.od")), messages);
    assertTrue(Files.exists(out.resolve("custom/instances.od")), messages);
    assertTrue(Files.exists(out.resolve("custom/MillingMachine.cdsym")), messages);
    assertContains(messages, "note: the input contains instance values; use -o or --od <file> "
        + "to write the object diagram");
    assertFalse(Files.exists(out.resolve("Template.od")), messages);
    assertContains(messages, "note: no instance values, no object diagram written");
  }
}
