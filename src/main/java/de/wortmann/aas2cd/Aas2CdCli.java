package de.wortmann.aas2cd;

import com.fasterxml.jackson.databind.JsonNode;
import de.se_rwth.commons.logging.Finding;
import de.wortmann.aas2cd.AasToCdTranslator.NamedEnvironment;
import de.wortmann.aas2cd.model.CdModel;
import de.wortmann.aas2cd.model.OdModel;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Command line entry point: {@code aas2cd [options] <aas-file>...}.
 *
 * <p>Exit codes: 0 success, 1 generated diagram invalid, 2 usage error, 3 input not readable.
 * The class diagram goes to stdout or the {@code -o} file; notes, validation findings and
 * errors go to stderr.
 */
public final class Aas2CdCli {

  /** Exit code: success. */
  static final int OK = 0;
  /** Exit code: the generated diagram is not valid CD4Code. */
  static final int INVALID = 1;
  /** Exit code: wrong command line. */
  static final int USAGE_ERROR = 2;
  /** Exit code: an input file cannot be read. */
  static final int INPUT_ERROR = 3;
  /** Exit code: with {@code --strict}, an input file violates the metamodel. */
  static final int INPUT_INVALID = 4;

  private static final String USAGE = """
      Usage: java -jar aas2cd-cli.jar [options] <aas-file>...

      Translates AAS V3.0 and V3.1 environments (.json, .xml or .aasx) into one UML/P class
      diagram (CD4Code) and validates it with the MontiCore CD4Code parser and context
      conditions. The input files are checked against the metamodel first; problems are
      reported with their line and column.

      Options:
        -o, --output <file>         write the class diagram to <file> (default: stdout)
            --plantuml <file>       also write the diagram as PlantUML to <file>
            --svg <file>            also render the diagram as SVG to <file>
            --pdf <file>            also render the diagram as PDF to <file>
            --plantuml-detail       PlantUML/SVG/PDF with units, short stereotype values,
                                    notes and translation notes
            --plantuml-style <s>    style of PlantUML/SVG/PDF: classic (default) or uml
                                    (black and white, members in CD4Code notation)
        -n, --name <name>           name of the class diagram (default: name of the first input)
        -p, --package <pkg>         package declaration of the class diagram
            --no-shells             omit classes for the asset administration shells
            --no-semantic-ids       omit <<semanticId="...">> stereotypes
            --no-merge              do not merge elements with equal semanticId into one class
            --merge-instances       merge instance submodels into their template's class
                                    instead of checking them against the template
            --no-documentation      omit descriptions, display names and IEC 61360
                                    information (unit, data type, definition)
            --od <file>             write the object diagram with the instance values to
                                    <file> (default: next to -o, Name.od, if the input
                                    contains instance values)
            --no-od                 never write an object diagram
            --od-plantuml <file>    also write the object diagram as PlantUML to <file>
            --od-svg <file>         also render the object diagram as SVG to <file>
            --od-pdf <file>         also render the object diagram as PDF to <file>
            --no-validate           skip MontiCore validation
            --no-input-check        do not check the input files against the metamodel
            --strict                stop with exit code 4 if an input file has errors
        -V, --version               show the version
        -h, --help                  show this help
      """;

  /** Not instantiable: static methods only. */
  private Aas2CdCli() {}

  /**
   * The version of aas2cd, from {@code aas2cd.properties}, which Maven fills in when building.
   *
   * @return the version, e.g. {@code 0.1.0}, or {@code unknown} outside a Maven build
   */
  static String version() {
    Properties properties = new Properties();
    try (InputStream in = Aas2CdCli.class.getResourceAsStream("/aas2cd.properties")) {
      if (in != null) {
        properties.load(in);
      }
      return properties.getProperty("version", "unknown");
    } catch (IOException e) {
      return "unknown";
    }
  }

  /**
   * Runs the command line and exits with its exit code.
   *
   * @param args command line arguments
   * @throws IOException if an output file cannot be written
   */
  public static void main(String[] args) throws IOException {
    System.exit(run(args));
  }

  /**
   * Runs the command line without exiting the JVM: parse, load, translate, validate, write.
   *
   * @param args command line arguments
   * @return the exit code
   * @throws IOException if an output file cannot be written
   */
  static int run(String... args) throws IOException {
    CliArguments arguments;
    try {
      arguments = CliArguments.parse(args);
    } catch (CliArguments.UsageException e) {
      if (CliArguments.UsageException.VERSION.equals(e.getMessage())) {
        System.out.println("aas2cd " + version());
      } else if (e.exitCode == OK) {
        System.out.print(USAGE);
      } else {
        System.err.println(e.getMessage() + "\n\n" + USAGE);
      }
      return e.exitCode;
    }
    List<NamedEnvironment> environments = new ArrayList<>();
    List<InputFinding> inputFindings = new ArrayList<>();
    for (Path in : arguments.inputs()) {
      try {
        environments.add(load(in, arguments.inputCheck(), inputFindings));
      } catch (IOException e) {
        System.err.println(InputChecker.ofLoadError(in.getFileName().toString(), e)
            .map(InputFinding::toString).orElse("error: " + e.getMessage()));
        return INPUT_ERROR;
      }
    }
    inputFindings.forEach(System.err::println);
    if (arguments.inputCheck() == CliArguments.InputCheck.STRICT
        && inputFindings.stream().anyMatch(InputFinding::isError)) {
      System.err.println("The input violates the AAS metamodel (see above); nothing written.");
      return INPUT_INVALID;
    }
    AasToCdTranslator.Translation translation = new AasToCdTranslator(arguments.options())
        .translateAll(arguments.diagramName(), arguments.packageName(), environments);
    CdModel cd = translation.classDiagram();
    String text = CdPrinter.print(cd);
    cd.warnings.forEach(w -> System.err.println("note: " + w));
    boolean valid = !arguments.validate() || validate(text);
    writeOutputs(arguments, cd, text);
    if (translation.objectDiagram().isPresent()) {
      valid &= writeObjectDiagram(arguments, cd, text, translation.objectDiagram().get());
    } else if (arguments.outputs().od() != null || arguments.outputs().odGraphics()) {
      System.err.println("note: no instance values, no object diagram written");
    }
    return valid ? OK : INVALID;
  }

  /**
   * Writes the object diagram (by default next to the class diagram, {@code Name.od}) and the
   * class diagram's symbol file it imports, and validates it.
   *
   * @return false if the object diagram is invalid
   */
  private static boolean writeObjectDiagram(CliArguments arguments, CdModel cd, String cdText,
      OdModel od) throws IOException {
    CliArguments.Outputs outputs = arguments.outputs();
    if (!outputs.objectDiagram()) {
      return true;
    }
    writeObjectDiagramGraphics(outputs, cd, od);
    Path target = outputs.od() != null ? outputs.od() : siblingOd(outputs.cd());
    if (target == null) {
      System.err.println("note: the input contains instance values; use -o or --od <file> to "
          + "write the object diagram");
      return true;
    }
    String odText = OdPrinter.print(od, cd.sources);
    od.warnings.forEach(w -> System.err.println("note: object diagram: " + w));
    write(target, odText);
    System.err.println("Wrote " + target + " (" + od.objects.size() + " objects, "
        + od.links.size() + " links)");
    Path folder = target.toAbsolutePath().getParent();
    Path symbols = folder.resolve(od.classDiagram.replace('.', '/') + ".cdsym");
    Files.createDirectories(symbols.getParent());
    CdValidator.validateAndStoreSymbols(cdText, symbols);
    System.err.println("Wrote " + symbols + " (class diagram symbols for the object diagram)");
    if (!arguments.validate()) {
      return true;
    }
    OdValidator.Result result = OdValidator.validate(odText, folder);
    result.findings().forEach(f ->
        System.err.println((f.isError() ? "error: " : "warning: ") + f));
    if (!result.isValid()) {
      System.err.println("The generated object diagram is not valid OD4Development (see above).");
    }
    return result.isValid();
  }

  /** The object diagram as PlantUML, SVG and PDF, if requested. */
  private static void writeObjectDiagramGraphics(CliArguments.Outputs outputs, CdModel cd,
      OdModel od) throws IOException {
    if (outputs.odGraphics()) {
      writeGraphics(OdPlantUmlPrinter.print(od, cd.sources, outputs.detail(), outputs.style()),
          outputs.odPlantUml(), outputs.odSvg(), outputs.odPdf(), "object diagram as ");
    }
  }

  /**
   * Writes a diagram as PlantUML, SVG and PDF, each if its file is given; notes on the
   * limitations of the PDF go to stderr.
   *
   * @param plantUml the diagram as PlantUML text
   * @param plantUmlFile PlantUML output file, or null
   * @param svg SVG output file, or null
   * @param pdf PDF output file, or null
   * @param what prefix of the format in the messages, e.g. {@code "object diagram as "}
   */
  private static void writeGraphics(String plantUml, Path plantUmlFile, Path svg, Path pdf,
      String what) throws IOException {
    if (plantUmlFile != null) {
      write(plantUmlFile, plantUml);
      System.err.println("Wrote " + plantUmlFile + " (" + what + "PlantUML)");
    }
    if (svg != null) {
      write(svg, SvgRenderer.render(plantUml));
      System.err.println("Wrote " + svg + " (" + what + "SVG)");
    }
    if (pdf != null) {
      byte[] document = DiagramRenderer.render(plantUml, DiagramRenderer.Format.PDF);
      createParent(pdf);
      Files.write(pdf, document);
      System.err.println("Wrote " + pdf + " (" + what + "PDF)");
      DiagramRenderer.pdfNotes(plantUml, document)
          .forEach(n -> System.err.println("note: " + pdf.getFileName() + ": " + n));
    }
  }

  /** {@code out/Name.od} for {@code out/Name.cd}; null without class diagram file. */
  private static Path siblingOd(Path cdFile) {
    if (cdFile == null) {
      return null;
    }
    String name = cdFile.getFileName().toString().replaceFirst("\\.[^.]*$", "");
    return cdFile.resolveSibling(name + ".od");
  }

  /** Loads all input files; the first unreadable file aborts. */
  /**
   * Loads one input file and, unless switched off, checks it against the metamodel.
   *
   * @param in the input file
   * @param check whether to check it
   * @param findings receives the problems found in it
   * @return the environment
   * @throws IOException if the file cannot be read or is no AAS environment
   */
  private static NamedEnvironment load(Path in, CliArguments.InputCheck check,
      List<InputFinding> findings) throws IOException {
    String fileName = in.getFileName().toString();
    byte[] content = Files.readAllBytes(in);
    JsonNode environment = AasLoader.load(fileName, content);
    if (check != CliArguments.InputCheck.OFF) {
      findings.addAll(InputChecker.check(fileName, content, environment));
    }
    return new NamedEnvironment(fileName, environment);
  }

  /** Validates the CD4Code text and reports all findings on stderr. */
  private static boolean validate(String text) {
    CdValidator.Result result = CdValidator.validate(text);
    for (Finding f : result.findings()) {
      System.err.println((f.isError() ? "error: " : "warning: ") + f);
    }
    if (!result.isValid()) {
      System.err.println("The generated class diagram is not valid CD4Code (see above).");
    }
    return result.isValid();
  }

  /** Writes CD4Code to the output file or stdout, and PlantUML, SVG and PDF if requested. */
  private static void writeOutputs(CliArguments arguments, CdModel cd, String text)
      throws IOException {
    CliArguments.Outputs outputs = arguments.outputs();
    if (outputs.cd() == null) {
      System.out.print(text);
    } else {
      write(outputs.cd(), text);
      System.err.println("Wrote " + outputs.cd() + " (" + cd.classes().size() + " classes, "
          + cd.enums().size() + " enums, " + cd.associations().size() + " associations)");
    }
    if (outputs.plantUml() != null || outputs.svg() != null || outputs.pdf() != null) {
      writeGraphics(PlantUmlPrinter.print(cd, outputs.detail(), outputs.style()),
          outputs.plantUml(), outputs.svg(), outputs.pdf(), "");
    }
  }

  /** Writes {@code text} as UTF-8, creating missing parent directories. */
  private static void write(Path file, String text) throws IOException {
    createParent(file);
    Files.writeString(file, text, StandardCharsets.UTF_8);
  }

  /** Creates the missing parent directories of {@code file}. */
  private static void createParent(Path file) throws IOException {
    if (file.getParent() != null) {
      Files.createDirectories(file.getParent());
    }
  }
}
