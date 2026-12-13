package de.wortmann.aas2cd;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Parsed command line of {@link Aas2CdCli}. The options are declared in two tables, flags and
 * options with a value, so that adding an option does not complicate the parser.
 *
 * @param inputs AAS files to translate, at least one
 * @param outputs where to write the results
 * @param name name of the class diagram, {@code null} for the name of the first input
 * @param packageName package of the class diagram, {@code null} for none
 * @param options translation options
 * @param validate whether to validate the result with MontiCore
 * @param inputCheck whether and how strictly to check the input files
 */
record CliArguments(List<Path> inputs, Outputs outputs, String name, String packageName,
    AasToCdTranslator.Options options, boolean validate, InputCheck inputCheck) {

  /** Checking the input files with {@link InputChecker}. */
  enum InputCheck {
    /** No check ({@code --no-input-check}). */
    OFF,
    /** Report problems and translate anyway (default). */
    REPORT,
    /** Report problems and stop on errors ({@code --strict}). */
    STRICT
  }

  /**
   * Output files.
   *
   * @param cd CD4Code output file, {@code null} for stdout
   * @param plantUml PlantUML output file, {@code null} for none
   * @param svg SVG output file, {@code null} for none
   * @param pdf PDF output file, {@code null} for none
   * @param detail level of detail of the PlantUML, SVG and PDF diagrams
   * @param style visual style of the PlantUML, SVG and PDF diagrams
   * @param od object diagram file, {@code null} for the default next to {@code cd}
   * @param objectDiagram whether to write an object diagram if there are instance values
   * @param odPlantUml PlantUML output file of the object diagram, {@code null} for none
   * @param odSvg SVG output file of the object diagram, {@code null} for none
   * @param odPdf PDF output file of the object diagram, {@code null} for none
   */
  record Outputs(Path cd, Path plantUml, Path svg, Path pdf, PlantUmlPrinter.Detail detail,
      PlantUmlPrinter.Style style, Path od, boolean objectDiagram, Path odPlantUml, Path odSvg, Path odPdf) {

    /**
     * Whether any graphic of the object diagram is requested.
     *
     * @return true if a PlantUML, SVG or PDF file of the object diagram is given
     */
    boolean odGraphics() {
      return odPlantUml != null || odSvg != null || odPdf != null;
    }
  }

  /** The command line cannot be run: help was requested or the arguments are wrong. */
  static final class UsageException extends Exception {
    private static final long serialVersionUID = 1L;

    /** Message of a request for the version ({@code -V}, {@code --version}). */
    static final String VERSION = "--version";

    /** Exit code to return: {@link Aas2CdCli#OK} for help, else the usage error code. */
    final int exitCode;

    /**
     * Creates the exception.
     *
     * @param message text for the user (printed before the usage), empty for help,
     *     {@link #VERSION} for the version
     * @param exitCode exit code to return
     */
    UsageException(String message, int exitCode) {
      super(message);
      this.exitCode = exitCode;
    }
  }

  /** Mutable state while parsing; turned into the immutable record at the end. */
  private static final class Builder {
    private final List<Path> inputs = new ArrayList<>();
    private Path output;
    private Path plantUml;
    private Path svg;
    private Path pdf;
    private Path od;
    private Path odPlantUml;
    private Path odSvg;
    private Path odPdf;
    private boolean objectDiagram = true;
    private PlantUmlPrinter.Detail detail = PlantUmlPrinter.Detail.COMPACT;
    private String style = "classic";
    private String name;
    private String packageName;
    private boolean shells = true;
    private boolean semanticIds = true;
    private boolean merge = true;
    private boolean documentation = true;
    private boolean mergeInstances;
    private boolean validate = true;
    private boolean inputCheck = true;
    private boolean strict;
  }

  /** Options that only print information: help (empty message) and version. */
  private static final Map<String, String> INFO = Map.of(
      "-h", "", "--help", "", "-V", UsageException.VERSION, "--version", UsageException.VERSION);

  /** Options without value and their effect. */
  private static final Map<String, Consumer<Builder>> FLAGS = Map.ofEntries(
      Map.entry("--no-shells", b -> { b.shells = false; }),
      Map.entry("--no-semantic-ids", b -> { b.semanticIds = false; }),
      Map.entry("--no-merge", b -> { b.merge = false; }),
      Map.entry("--no-documentation", b -> { b.documentation = false; }),
      Map.entry("--no-od", b -> { b.objectDiagram = false; }),
      // former name of --no-documentation, kept for compatibility
      Map.entry("--no-concept-descriptions", b -> { b.documentation = false; }),
      Map.entry("--no-validate", b -> { b.validate = false; }),
      Map.entry("--no-input-check", b -> { b.inputCheck = false; }),
      Map.entry("--strict", b -> { b.strict = true; }),
      Map.entry("--merge-instances", b -> { b.mergeInstances = true; }),
      Map.entry("--plantuml-detail", b -> { b.detail = PlantUmlPrinter.Detail.DETAILED; }));

  /** Options with a value and their effect. */
  private static final Map<String, BiConsumer<Builder, String>> VALUED = Map.ofEntries(
      Map.entry("-o", (b, v) -> { b.output = Path.of(v); }),
      Map.entry("--output", (b, v) -> { b.output = Path.of(v); }),
      Map.entry("--plantuml", (b, v) -> { b.plantUml = Path.of(v); }),
      Map.entry("--svg", (b, v) -> { b.svg = Path.of(v); }),
      Map.entry("--pdf", (b, v) -> { b.pdf = Path.of(v); }),
      Map.entry("--plantuml-style", (b, v) -> { b.style = v; }),
      Map.entry("--od", (b, v) -> { b.od = Path.of(v); }),
      Map.entry("--od-plantuml", (b, v) -> { b.odPlantUml = Path.of(v); }),
      Map.entry("--od-svg", (b, v) -> { b.odSvg = Path.of(v); }),
      Map.entry("--od-pdf", (b, v) -> { b.odPdf = Path.of(v); }),
      Map.entry("-n", (b, v) -> { b.name = v; }),
      Map.entry("--name", (b, v) -> { b.name = v; }),
      Map.entry("-p", (b, v) -> { b.packageName = v; }),
      Map.entry("--package", (b, v) -> { b.packageName = v; }));

  /**
   * The style named on the command line: {@code classic} or {@code uml}, in any case.
   *
   * @param name value of {@code --plantuml-style}
   * @return the style
   * @throws UsageException for any other name
   */
  private static PlantUmlPrinter.Style style(String name) throws UsageException {
    for (PlantUmlPrinter.Style style : PlantUmlPrinter.Style.values()) {
      if (style.name().equals(name.toUpperCase(Locale.ROOT))) {
        return style;
      }
    }
    throw new UsageException("Unknown PlantUML style " + name + " (classic or uml)",
        Aas2CdCli.USAGE_ERROR);
  }

  /**
   * Parses the command line.
   *
   * @param args command line arguments
   * @return the parsed arguments
   * @throws UsageException for {@code -h}/{@code --help}, {@code -V}/{@code --version},
   *     unknown options, options without
   *     value, and a missing input file
   */
  static CliArguments parse(String... args) throws UsageException {
    Builder b = new Builder();
    Deque<String> rest = new ArrayDeque<>(List.of(args));
    while (!rest.isEmpty()) {
      String arg = rest.poll();
      if (INFO.containsKey(arg)) {
        throw new UsageException(INFO.get(arg), Aas2CdCli.OK);
      } else if (FLAGS.containsKey(arg)) {
        FLAGS.get(arg).accept(b);
      } else if (VALUED.containsKey(arg)) {
        if (rest.isEmpty()) {
          throw new UsageException("Option " + arg + " needs a value", Aas2CdCli.USAGE_ERROR);
        }
        VALUED.get(arg).accept(b, rest.poll());
      } else if (arg.startsWith("-")) {
        throw new UsageException("Unknown option " + arg, Aas2CdCli.USAGE_ERROR);
      } else {
        b.inputs.add(Path.of(arg));
      }
    }
    if (b.inputs.isEmpty()) {
      throw new UsageException("No input file", Aas2CdCli.USAGE_ERROR);
    }
    return new CliArguments(List.copyOf(b.inputs),
        new Outputs(b.output, b.plantUml, b.svg, b.pdf, b.detail, style(b.style), b.od,
            b.objectDiagram,
            b.odPlantUml, b.odSvg, b.odPdf), b.name,
        b.packageName,
        new AasToCdTranslator.Options(b.shells, b.semanticIds, b.merge, b.documentation,
            b.mergeInstances),
        b.validate, inputCheck(b));
  }

  /** The input check the flags select; {@code --strict} contradicts {@code --no-input-check}. */
  private static InputCheck inputCheck(Builder b) throws UsageException {
    if (b.strict && !b.inputCheck) {
      throw new UsageException("--strict needs the input check; omit --no-input-check",
          Aas2CdCli.USAGE_ERROR);
    }
    if (!b.inputCheck) {
      return InputCheck.OFF;
    }
    return b.strict ? InputCheck.STRICT : InputCheck.REPORT;
  }

  /**
   * Name of the class diagram: the {@code -n} option, else the name of the first input file
   * without extension.
   *
   * @return the diagram name
   */
  String diagramName() {
    return name != null ? name
        : inputs.get(0).getFileName().toString().replaceFirst("\\.[^.]*$", "");
  }
}
