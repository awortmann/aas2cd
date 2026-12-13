package de.wortmann.aas2cd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.wortmann.aas2cd.CliArguments.UsageException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * U4: unit tests of {@link CliArguments}, the parsing of the command line: defaults, every
 * option, the order of options and inputs, and the usage errors. T16 runs the command line as a
 * whole.
 */
@DisplayName("U4: CliArguments")
class CliArgumentsTest {

  /** Only an input: all outputs and options have their defaults. */
  @DisplayName("Standardwerte")
  @Test
  void defaults() throws UsageException {
    CliArguments a = CliArguments.parse("in.json");
    assertEquals(List.of(Path.of("in.json")), a.inputs());
    assertNull(a.outputs().cd());
    assertNull(a.outputs().plantUml());
    assertNull(a.outputs().svg());
    assertNull(a.outputs().pdf());
    assertNull(a.outputs().od());
    assertNull(a.outputs().odPlantUml());
    assertNull(a.outputs().odSvg());
    assertNull(a.outputs().odPdf());
    assertFalse(a.outputs().odGraphics());
    assertTrue(a.outputs().objectDiagram());
    assertEquals(PlantUmlPrinter.Detail.COMPACT, a.outputs().detail());
    assertEquals(PlantUmlPrinter.Style.CLASSIC, a.outputs().style());
    assertNull(a.name());
    assertNull(a.packageName());
    assertTrue(a.validate());
    assertEquals(CliArguments.InputCheck.REPORT, a.inputCheck());
    assertEquals(new AasToCdTranslator.Options(true, true, true, true, false), a.options());
  }

  /** Every option with value, in short and long form, between several inputs. */
  @DisplayName("Optionen mit Wert")
  @Test
  void valuedOptions() throws UsageException {
    CliArguments a = CliArguments.parse("a.json", "-o", "out/A.cd", "--plantuml", "a.puml",
        "b.aasx", "--svg", "a.svg", "--od", "a.od", "--od-plantuml", "a-od.puml", "--od-svg",
        "a-od.svg", "--pdf", "a.pdf", "--od-pdf", "a-od.pdf", "--plantuml-style", "UML", "-n", "Name",
        "-p", "de.example");
    assertEquals(List.of(Path.of("a.json"), Path.of("b.aasx")), a.inputs());
    assertEquals(Path.of("out/A.cd"), a.outputs().cd());
    assertEquals(Path.of("a.puml"), a.outputs().plantUml());
    assertEquals(Path.of("a.svg"), a.outputs().svg());
    assertEquals(Path.of("a.od"), a.outputs().od());
    assertEquals(Path.of("a-od.puml"), a.outputs().odPlantUml());
    assertEquals(Path.of("a-od.svg"), a.outputs().odSvg());
    assertEquals(Path.of("a.pdf"), a.outputs().pdf());
    assertEquals(Path.of("a-od.pdf"), a.outputs().odPdf());
    assertEquals(PlantUmlPrinter.Style.UML, a.outputs().style());
    assertTrue(a.outputs().odGraphics());
    assertEquals("Name", a.name());
    assertEquals("de.example", a.packageName());

    CliArguments longForm = CliArguments.parse("--output", "x.cd", "--name", "X",
        "--package", "p", "x.json");
    assertEquals(Path.of("x.cd"), longForm.outputs().cd());
    assertEquals("X", longForm.name());
    assertEquals("p", longForm.packageName());
  }

  /** Every flag switches its setting. */
  @DisplayName("Schalter")
  @Test
  void flags() throws UsageException {
    CliArguments a = CliArguments.parse("--no-shells", "--no-semantic-ids", "--no-merge",
        "--no-documentation", "--merge-instances", "--no-od", "--no-validate",
        "--plantuml-detail", "in.json");
    assertEquals(new AasToCdTranslator.Options(false, false, false, false, true), a.options());
    assertFalse(a.outputs().objectDiagram());
    assertFalse(a.validate());
    assertEquals(PlantUmlPrinter.Detail.DETAILED, a.outputs().detail());
    assertEquals(CliArguments.InputCheck.STRICT,
        CliArguments.parse("--strict", "in.json").inputCheck());
    assertEquals(CliArguments.InputCheck.OFF,
        CliArguments.parse("--no-input-check", "in.json").inputCheck());
    // former name of --no-documentation
    assertFalse(CliArguments.parse("--no-concept-descriptions", "in.json").options()
        .documentation());
  }

  /** Help and version end parsing with exit code 0, even after other arguments. */
  @DisplayName("Hilfe und Version")
  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"-h", "--help", "-V", "--version"})
  void helpAndVersion(String option) {
    UsageException e = assertThrows(UsageException.class,
        () -> CliArguments.parse("in.json", option, "--unknown"));
    assertEquals(Aas2CdCli.OK, e.exitCode);
    boolean version = option.contains("V") || option.contains("version");
    assertEquals(version ? UsageException.VERSION : "", e.getMessage());
  }

  /** Unknown options, missing values and missing inputs are usage errors (exit code 2). */
  @DisplayName("Aufruffehler")
  @Test
  void usageErrors() {
    assertUsageError("Unknown option --unknown", "--unknown", "in.json");
    assertUsageError("Unknown option -x", "in.json", "-x");
    assertUsageError("Option -o needs a value", "in.json", "-o");
    assertUsageError("Option --od needs a value", "in.json", "--od");
    assertUsageError("No input file");
    assertUsageError("No input file", "-o", "out.cd");
    assertUsageError("Unknown PlantUML style fancy (classic or uml)", "in.json",
        "--plantuml-style", "fancy");
    assertUsageError("--strict needs the input check; omit --no-input-check", "--strict",
        "--no-input-check", "in.json");
  }

  private static void assertUsageError(String message, String... args) {
    UsageException e = assertThrows(UsageException.class, () -> CliArguments.parse(args));
    assertEquals(Aas2CdCli.USAGE_ERROR, e.exitCode);
    assertEquals(message, e.getMessage());
  }

  /** A value that looks like an option is taken as value. */
  @DisplayName("Optionswert mit Bindestrich")
  @Test
  void valueStartingWithDash() throws UsageException {
    assertEquals("-name-", CliArguments.parse("-n", "-name-", "in.json").name());
  }
}
