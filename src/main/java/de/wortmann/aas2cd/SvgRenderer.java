package de.wortmann.aas2cd;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import net.sourceforge.plantuml.FileFormat;
import net.sourceforge.plantuml.FileFormatOption;
import net.sourceforge.plantuml.SourceStringReader;
import net.sourceforge.plantuml.security.SecurityProfile;
import net.sourceforge.plantuml.security.SecurityUtils;

/**
 * Renders PlantUML text as SVG with the PlantUML library.
 *
 * <p>The diagram is laid out with PlantUML's built-in Java layout engine (Smetana) instead of
 * Graphviz, so that no external program has to be installed.
 *
 * <p>PlantUML runs with its most restrictive security profile, {@code SANDBOX}: directives such
 * as {@code !include}, {@code !includeurl}, {@code <img:...>} or {@code %getenv} cannot read
 * files, URLs or environment variables. This makes it safe to render PlantUML text from
 * untrusted sources, for example in a web service. The profile applies to the whole JVM.
 */
public final class SvgRenderer {

  /** Pragma that selects the built-in layout engine. */
  static final String SMETANA = "!pragma layout smetana";

  /** System property (or environment variable) from which PlantUML reads its security profile. */
  static final String SECURITY_PROFILE = "PLANTUML_SECURITY_PROFILE";

  /** Not instantiable: static methods only. */
  private SvgRenderer() {}

  /**
   * Renders a PlantUML diagram as SVG.
   *
   * @param plantUml PlantUML text from {@code @startuml} to {@code @enduml}
   * @return the SVG document
   * @throws IOException if PlantUML cannot render the diagram, or if PlantUML was already set up
   *     with a less restrictive security profile in this JVM
   */
  public static String render(String plantUml) throws IOException {
    // PlantUML measures text with AWT; without headless mode, AWT connects to the window server
    // (on macOS it may block indefinitely in environments without a GUI session)
    System.setProperty("java.awt.headless", "true");
    // the system property takes precedence over an environment variable of the same name
    System.setProperty(SECURITY_PROFILE, SecurityProfile.SANDBOX.name());
    SecurityProfile profile = SecurityUtils.getSecurityProfile();
    if (profile != SecurityProfile.SANDBOX) {
      throw new IOException("PlantUML runs with security profile " + profile
          + " instead of SANDBOX; it was set up before aas2cd rendered a diagram");
    }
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
