package de.wortmann.aas2cd;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import net.sourceforge.plantuml.FileFormat;
import net.sourceforge.plantuml.FileFormatOption;
import net.sourceforge.plantuml.SourceStringReader;

/**
 * Renders PlantUML text as SVG with the PlantUML library.
 *
 * <p>The diagram is laid out with PlantUML's built-in Java layout engine (Smetana) instead of
 * Graphviz, so that no external program has to be installed.
 */
final class SvgRenderer {

  /** Pragma that selects the built-in layout engine. */
  static final String SMETANA = "!pragma layout smetana";

  /** Not instantiable: static methods only. */
  private SvgRenderer() {}

  /**
   * Renders a PlantUML diagram as SVG.
   *
   * @param plantUml PlantUML text from {@code @startuml} to {@code @enduml}
   * @return the SVG document
   * @throws IOException if PlantUML cannot render the diagram
   */
  static String render(String plantUml) throws IOException {
    // PlantUML measures text with AWT; without headless mode, AWT connects to the window server
    // (on macOS it may block indefinitely in environments without a GUI session)
    System.setProperty("java.awt.headless", "true");
    String source = plantUml.replaceFirst("@startuml\\n", "@startuml\n" + SMETANA + "\n");
    ByteArrayOutputStream svg = new ByteArrayOutputStream();
    new SourceStringReader(source).outputImage(svg, new FileFormatOption(FileFormat.SVG));
    String result = svg.toString(StandardCharsets.UTF_8);
    if (!result.contains("<svg")) {
      throw new IOException("PlantUML did not produce an SVG diagram");
    }
    return result;
  }
}
