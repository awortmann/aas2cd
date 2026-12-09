package de.wortmann.aas2cd;

import de.se_rwth.commons.logging.Finding;
import de.wortmann.aas2cd.AasToCdTranslator.NamedEnvironment;
import de.wortmann.aas2cd.model.CdModel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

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

  private static final String USAGE = """
      Usage: java -jar aas2cd-cli.jar [options] <aas-file>...

      Translates AAS V3.0 environments (.json, .xml or .aasx) into one UML/P class diagram
      (CD4Code) and validates it with the MontiCore CD4Code parser and context conditions.

      Options:
        -o, --output <file>         write the class diagram to <file> (default: stdout)
            --plantuml <file>       also write the diagram as PlantUML to <file>
        -n, --name <name>           name of the class diagram (default: name of the first input)
        -p, --package <pkg>         package declaration of the class diagram
            --no-shells             omit classes for the asset administration shells
            --no-semantic-ids       omit <<semanticId="...">> stereotypes
            --no-merge              do not merge elements with equal semanticId into one class
            --no-concept-descriptions
                                    omit IEC 61360 information (unit, data type, definition)
            --no-validate           skip MontiCore validation
        -h, --help                  show this help
      """;

  /** Not instantiable: static methods only. */
  private Aas2CdCli() {}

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
      if (e.exitCode == OK) {
        System.out.print(USAGE);
      } else {
        System.err.println(e.getMessage() + "\n\n" + USAGE);
      }
      return e.exitCode;
    }
    List<NamedEnvironment> environments;
    try {
      environments = load(arguments.inputs());
    } catch (IOException e) {
      System.err.println("error: " + e.getMessage());
      return INPUT_ERROR;
    }
    CdModel cd = new AasToCdTranslator(arguments.options())
        .translate(arguments.diagramName(), environments);
    cd.packageName = arguments.packageName();
    String text = CdPrinter.print(cd);
    cd.warnings.forEach(w -> System.err.println("note: " + w));
    boolean valid = !arguments.validate() || validate(text);
    writeOutputs(arguments, cd, text);
    return valid ? OK : INVALID;
  }

  /** Loads all input files; the first unreadable file aborts. */
  private static List<NamedEnvironment> load(List<Path> inputs) throws IOException {
    List<NamedEnvironment> environments = new ArrayList<>();
    for (Path in : inputs) {
      environments.add(new NamedEnvironment(in.getFileName().toString(), AasLoader.load(in)));
    }
    return environments;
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

  /** Writes CD4Code to the output file or stdout, and PlantUML if requested. */
  private static void writeOutputs(CliArguments arguments, CdModel cd, String text)
      throws IOException {
    if (arguments.output() == null) {
      System.out.print(text);
    } else {
      write(arguments.output(), text);
      System.err.println("Wrote " + arguments.output() + " (" + cd.classes().size()
          + " classes, " + cd.enums().size() + " enums, " + cd.associations().size()
          + " associations)");
    }
    if (arguments.plantUml() != null) {
      write(arguments.plantUml(), PlantUmlPrinter.print(cd));
      System.err.println("Wrote " + arguments.plantUml() + " (PlantUML)");
    }
  }

  /** Writes {@code text} as UTF-8, creating missing parent directories. */
  private static void write(Path file, String text) throws IOException {
    if (file.getParent() != null) {
      Files.createDirectories(file.getParent());
    }
    Files.writeString(file, text, StandardCharsets.UTF_8);
  }
}
